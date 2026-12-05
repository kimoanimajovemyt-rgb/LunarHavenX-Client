package com.lunarhavenx.android

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Cofre local para payloads de sessão emitidos por provedores de autenticação.
 *
 * O conteúdo é criptografado com AES-256-GCM e uma chave não exportável do
 * Android Keystore. Esta classe não realiza login nem cria tokens.
 */
class AndroidSecureSessionStore(context: Context) {
    private val appContext = context.applicationContext
    private val sessionFile = File(appContext.noBackupFilesDir, "lhx-auth/session-v1.bin")

    @Synchronized
    fun save(payload: ByteArray) {
        require(payload.isNotEmpty()) { "A sessão não pode estar vazia." }
        require(payload.size <= MAX_PAYLOAD_BYTES) { "Payload de sessão excede o limite permitido." }

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        cipher.updateAAD(AAD)
        val encrypted = cipher.doFinal(payload)
        val iv = cipher.iv
        require(iv.size == GCM_IV_BYTES) { "IV criptográfico inesperado." }

        val parent = sessionFile.parentFile ?: error("Diretório privado indisponível.")
        if (!parent.exists() && !parent.mkdirs()) error("Não foi possível criar o diretório privado.")
        val temporary = File(parent, "${sessionFile.name}.tmp")
        try {
            FileOutputStream(temporary).use { output ->
                output.write(MAGIC)
                output.write(iv.size)
                output.write(iv)
                output.write(encrypted)
                output.fd.sync()
            }
            if (sessionFile.exists() && !sessionFile.delete()) {
                error("Não foi possível substituir a sessão anterior.")
            }
            if (!temporary.renameTo(sessionFile)) {
                error("Não foi possível concluir a gravação segura.")
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    @Synchronized
    fun read(): ByteArray? {
        if (!sessionFile.exists()) return null
        val bytes = sessionFile.readBytes()
        if (bytes.size < MAGIC.size + 1 + GCM_IV_BYTES + GCM_TAG_BYTES ||
            bytes.size > MAX_PAYLOAD_BYTES + MAGIC.size + 1 + GCM_IV_BYTES + GCM_TAG_BYTES ||
            !bytes.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)
        ) {
            throw SecureSessionException("Arquivo de sessão inválido.")
        }

        val ivLength = bytes[MAGIC.size].toInt() and 0xff
        if (ivLength != GCM_IV_BYTES || bytes.size <= MAGIC.size + 1 + ivLength) {
            throw SecureSessionException("Formato de sessão inválido.")
        }
        val ivStart = MAGIC.size + 1
        val iv = bytes.copyOfRange(ivStart, ivStart + ivLength)
        val ciphertext = bytes.copyOfRange(ivStart + ivLength, bytes.size)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getExistingKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(AAD)
            cipher.doFinal(ciphertext)
        } catch (error: AEADBadTagException) {
            throw SecureSessionException("A sessão não pôde ser autenticada; é necessário entrar novamente.", error)
        } catch (error: Exception) {
            throw SecureSessionException("Não foi possível abrir a sessão segura.", error)
        }
    }

    @Synchronized
    fun clear() {
        if (sessionFile.exists() && !sessionFile.delete()) {
            throw SecureSessionException("Não foi possível remover a sessão local.")
        }
    }

    /** Cria/verifica o cofre sem gravar credenciais. */
    @Synchronized
    fun isAvailable(): Boolean = runCatching { getOrCreateKey(); true }.getOrDefault(false)

    private fun getExistingKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        return keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            ?: throw SecureSessionException("Chave local ausente; é necessário entrar novamente.")
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .setUserAuthenticationRequired(false)
                .build()
        )
        return generator.generateKey()
    }

    class SecureSessionException(message: String, cause: Throwable? = null) : Exception(message, cause)

    companion object {
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "com.lunarhavenx.android.session.aesgcm.v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BYTES = 16
        private const val MAX_PAYLOAD_BYTES = 1024 * 1024
        private val MAGIC = byteArrayOf(0x4c, 0x48, 0x58, 0x53, 0x01)
        private val AAD = "LunarHavenX Android secure session v1".toByteArray(Charsets.UTF_8)
    }
}
