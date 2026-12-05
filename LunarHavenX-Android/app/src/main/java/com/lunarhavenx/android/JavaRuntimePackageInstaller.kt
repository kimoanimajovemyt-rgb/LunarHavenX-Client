package com.lunarhavenx.android

import android.content.Context
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.ZipInputStream

/**
 * Installs a curated Android Java runtime ZIP into app-private storage.
 *
 * Call install() from a background dispatcher/thread. The caller must obtain the SHA-256
 * from a trusted, reviewed runtime catalog; this class never trusts a download without it.
 * ZIP packages must contain <archiveRoot>/bin/java and <archiveRoot>/release.
 */
class JavaRuntimePackageInstaller(context: Context) {
    private val appContext = context.applicationContext

    data class PackageSpec(
        val downloadUrl: String,
        val sha256: String,
        val abi: String,
        val javaMajor: Int,
        val archiveRoot: String
    )

    sealed class InstallResult {
        data class Success(val runtime: JavaRuntimeManager.RuntimeInfo) : InstallResult()
        data class Failure(val reason: String) : InstallResult()
    }

    fun install(spec: PackageSpec): InstallResult {
        validateSpec(spec)?.let { return InstallResult.Failure(it) }

        val destination = runCatching {
            JavaRuntimeManager.runtimeHome(appContext, spec.abi, spec.javaMajor)
        }.getOrElse { return InstallResult.Failure("Destino do runtime inválido.") }

        val parent = destination.parentFile
            ?: return InstallResult.Failure("Diretório de instalação inválido.")
        if (!parent.exists() && !parent.mkdirs()) {
            return InstallResult.Failure("Não foi possível criar o diretório privado.")
        }

        val staging = File(parent, ".java-${spec.javaMajor}.staging")
        val archive = File(parent, ".java-${spec.javaMajor}.download")
        runCatching { staging.deleteRecursively() }
        runCatching { archive.delete() }

        return try {
            download(spec.downloadUrl, archive)
            val actualHash = sha256(archive)
            if (!actualHash.equals(spec.sha256, ignoreCase = true)) {
                return InstallResult.Failure("A verificação SHA-256 do runtime falhou.")
            }

            if (!staging.mkdirs()) {
                return InstallResult.Failure("Não foi possível preparar a instalação temporária.")
            }

            extractZipSafely(archive, staging, spec.archiveRoot)
            val javaHome = staging
            val javaExecutable = File(javaHome, "bin/java")
            if (!javaExecutable.isFile) {
                return InstallResult.Failure("O pacote não contém bin/java no local esperado.")
            }
            if (!javaExecutable.setExecutable(true, true) && !javaExecutable.canExecute()) {
                return InstallResult.Failure("Não foi possível habilitar a execução do Java.")
            }

            val check = JavaRuntimeManager.inspect(javaHome, spec.abi, spec.javaMajor)
            if (!check.installed || check.info == null) {
                return InstallResult.Failure(check.reason ?: "Runtime incompatível.")
            }

            // Replace only after the new runtime has passed hash, archive and metadata checks.
            val backup = File(parent, ".java-${spec.javaMajor}.previous")
            runCatching { backup.deleteRecursively() }
            if (destination.exists() && !destination.renameTo(backup)) {
                return InstallResult.Failure("Não foi possível preservar a instalação anterior.")
            }
            if (!staging.renameTo(destination)) {
                if (backup.exists()) backup.renameTo(destination)
                return InstallResult.Failure("Não foi possível finalizar a instalação.")
            }
            runCatching { backup.deleteRecursively() }

            val installed = JavaRuntimeManager.inspect(destination, spec.abi, spec.javaMajor)
            if (!installed.installed || installed.info == null) {
                return InstallResult.Failure("A validação final do runtime falhou.")
            }
            InstallResult.Success(installed.info)
        } catch (e: Exception) {
            InstallResult.Failure(e.message?.take(240) ?: "Falha ao instalar o runtime.")
        } finally {
            runCatching { archive.delete() }
            // Preserve staging only if it was atomically moved to destination (then it no longer exists).
            runCatching { staging.deleteRecursively() }
        }
    }

    private fun validateSpec(spec: PackageSpec): String? {
        if (spec.abi != JavaRuntimeManager.ABI_ARM64 && spec.abi != JavaRuntimeManager.ABI_ARM32) {
            return "ABI ainda não suportada pelo instalador."
        }
        if (spec.javaMajor < 8) return "Versão Java inválida."
        if (!spec.sha256.matches(Regex("(?i)^[a-f0-9]{64}$"))) {
            return "É obrigatório informar um SHA-256 válido de 64 caracteres."
        }
        if (!spec.archiveRoot.matches(Regex("^[A-Za-z0-9._/-]+/?$")) ||
            spec.archiveRoot.startsWith("/") ||
            spec.archiveRoot.split("/").any { it == ".." }
        ) return "Raiz do pacote inválida."
        val normalized = spec.downloadUrl.trim()
        val url = runCatching { URL(normalized) }.getOrNull()
            ?: return "URL de download inválida."
        if (url.protocol != "https" || !isAllowedRuntimeHost(url.host)) {
            return "O runtime deve vir de um host HTTPS previamente aprovado."
        }
        return null
    }

    private fun download(initialUrl: String, target: File) {
        var current = URL(initialUrl)
        var redirects = 0
        while (true) {
            if (current.protocol != "https" || !isAllowedRuntimeHost(current.host)) {
                throw IllegalStateException("Redirecionamento para host não aprovado.")
            }
            val connection = (current.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "LunarHavenX-Android")
            }
            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    if (++redirects > 5) throw IllegalStateException("Muitos redirecionamentos.")
                    val location = connection.getHeaderField("Location")
                        ?: throw IllegalStateException("Redirecionamento sem destino.")
                    current = URL(current, location)
                    continue
                }
                if (code !in 200..299) throw IllegalStateException("Download HTTP $code.")
                val length = connection.contentLengthLong
                if (length > MAX_DOWNLOAD_BYTES) throw IllegalStateException("Pacote excede o limite permitido.")
                connection.inputStream.use { input ->
                    FileOutputStream(target).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > MAX_DOWNLOAD_BYTES) {
                                throw IllegalStateException("Pacote excede o limite permitido.")
                            }
                            output.write(buffer, 0, count)
                        }
                        output.fd.sync()
                    }
                }
                return
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun extractZipSafely(archive: File, staging: File, archiveRoot: String) {
        val root = archiveRoot.trim('/').let { if (it.isEmpty()) "" else "$it/" }
        val canonicalRoot = staging.canonicalFile
        var extractedBytes = 0L
        var foundRelease = false
        var foundJava = false

        ZipInputStream(BufferedInputStream(FileInputStream(archive))).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name.replace('\\', '/')
                if (!isSafeArchivePath(name)) throw IllegalStateException("Caminho inseguro no ZIP.")
                if (!name.startsWith(root)) {
                    zip.closeEntry()
                    continue
                }
                val relative = name.removePrefix(root).trimStart('/')
                if (relative.isEmpty()) {
                    zip.closeEntry()
                    continue
                }
                val output = File(staging, relative)
                val canonical = output.canonicalFile
                if (canonical != canonicalRoot && !canonical.path.startsWith(canonicalRoot.path + File.separator)) {
                    throw IllegalStateException("Entrada ZIP fora do diretório temporário.")
                }
                if (entry.isDirectory) {
                    if (!output.exists() && !output.mkdirs()) throw IllegalStateException("Falha ao criar diretório.")
                } else {
                    output.parentFile?.let { if (!it.exists() && !it.mkdirs()) throw IllegalStateException("Falha ao criar pasta.") }
                    BufferedOutputStream(FileOutputStream(output)).use { out ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val count = zip.read(buffer)
                            if (count < 0) break
                            extractedBytes += count
                            if (extractedBytes > MAX_EXTRACTED_BYTES) {
                                throw IllegalStateException("Runtime descompactado excede o limite permitido.")
                            }
                            out.write(buffer, 0, count)
                        }
                    }
                    if (relative == "release") foundRelease = true
                    if (relative == "bin/java") foundJava = true
                }
                zip.closeEntry()
            }
        }
        if (!foundRelease || !foundJava) {
            throw IllegalStateException("Pacote incompleto: release ou bin/java ausente.")
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(Locale.ROOT, it) }
    }

    companion object {
        private const val MAX_DOWNLOAD_BYTES = 1_500L * 1024L * 1024L
        private const val MAX_EXTRACTED_BYTES = 3_000L * 1024L * 1024L

        internal fun isAllowedRuntimeHost(host: String): Boolean {
            val normalized = host.lowercase(Locale.ROOT)
            return normalized == "github.com" ||
                normalized == "objects.githubusercontent.com" ||
                normalized == "release-assets.githubusercontent.com"
        }

        internal fun isSafeArchivePath(path: String): Boolean {
            if (path.isBlank() || path.startsWith("/") || path.startsWith("\\")) return false
            if (Regex("^[A-Za-z]:").containsMatchIn(path)) return false
            return path.replace('\\', '/').split('/').none { it == ".." || it == "." }
        }
    }
}
