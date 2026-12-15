package com.lunarhavenx.android

import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Installs the official, unmodified Minecraft Java version files into app-private storage.
 *
 * This is an installer only: Android-specific LWJGL/native libraries and the game launch
 * process must be supplied by the separately audited Android game engine before play is enabled.
 */
internal class MinecraftVersionInstaller(
    private val connectionFactory: (URL) -> HttpURLConnection = {
        it.openConnection() as HttpURLConnection
    }
) {
    data class Progress(val completed: Int, val total: Int, val currentFile: String)

    data class InstallResult(
        val versionId: String,
        val versionDirectory: File,
        val clientJar: File,
        val assetIndexId: String,
        val downloadedFiles: Int
    )

    fun install(
        versionId: String,
        gameDirectory: File,
        onProgress: (Progress) -> Unit = {}
    ): InstallResult = synchronized(INSTALL_LOCK) { installLocked(versionId, gameDirectory, onProgress) }

    private fun installLocked(
        versionId: String,
        gameDirectory: File,
        onProgress: (Progress) -> Unit
    ): InstallResult {
        require(versionId.matches(Regex("""[A-Za-z0-9._-]{1,64}"""))) {
            "Identificador de versão inválido."
        }
        val versionsDirectory = File(gameDirectory, "versions")
        val versionDirectory = safeChild(versionsDirectory, versionId)
        if (!versionDirectory.exists() && !versionDirectory.mkdirs()) {
            throw InstallException("Não foi possível criar a pasta da versão.")
        }

        val manifest = getJson(MANIFEST_URL)
        val versionEntry = manifest.getJSONArray("versions").let { entries ->
            (0 until entries.length()).map { entries.getJSONObject(it) }
                .firstOrNull { it.optString("id") == versionId }
        } ?: throw InstallException("A versão $versionId não existe no manifesto oficial.")

        val metadataUrl = requireAllowedUrl(versionEntry.getString("url"))
        val metadata = getJson(metadataUrl)
        if (metadata.optString("id") != versionId) {
            throw InstallException("Os metadados recebidos não correspondem à versão solicitada.")
        }

        val versionJson = safeChild(versionDirectory, "$versionId.json")
        writeBytes(versionJson, metadata.toString().toByteArray(Charsets.UTF_8))
        val client = metadata.optJSONObject("downloads")?.optJSONObject("client")
            ?: throw InstallException("O manifesto não contém o arquivo client.jar.")
        val clientJar = safeChild(versionDirectory, "$versionId.jar")

        val tasks = mutableListOf<DownloadTask>()
        tasks += DownloadTask(
            requireAllowedUrl(client.getString("url")),
            clientJar,
            client.optString("sha1").takeIf { it.isNotBlank() },
            client.optLong("size", -1L).coerceAtMost(MAX_FILE_BYTES)
        )

        val librariesDirectory = File(gameDirectory, "libraries")
        val libraries = metadata.optJSONArray("libraries")
        if (libraries != null) {
            for (i in 0 until libraries.length()) {
                val library = libraries.optJSONObject(i) ?: continue
                if (!isAllowedByRules(library.optJSONArray("rules"))) continue
                val artifact = library.optJSONObject("downloads")?.optJSONObject("artifact") ?: continue
                val relativePath = artifact.optString("path")
                if (relativePath.isBlank()) continue
                tasks += DownloadTask(
                    requireAllowedUrl(artifact.getString("url")),
                    safeChild(librariesDirectory, relativePath),
                    artifact.optString("sha1").takeIf { it.isNotBlank() },
                    artifact.optLong("size", -1L).coerceAtMost(MAX_FILE_BYTES)
                )
                // Classifier natives in Mojang's desktop metadata are deliberately not installed:
                // Linux x86 natives are not Android ARM64 binaries.
            }
        }

        val assetIndex = metadata.optJSONObject("assetIndex")
            ?: throw InstallException("O manifesto não contém o índice de assets.")
        val assetIndexId = assetIndex.getString("id")
        val assetIndexFile = safeChild(File(gameDirectory, "assets/indexes"), "$assetIndexId.json")
        tasks += DownloadTask(
            requireAllowedUrl(assetIndex.getString("url")),
            assetIndexFile,
            assetIndex.optString("sha1").takeIf { it.isNotBlank() },
            assetIndex.optLong("size", -1L).coerceAtMost(MAX_FILE_BYTES)
        )

        // Download metadata, client, libraries and the asset index first.
        downloadTasks(tasks, onProgress)
        val indexJson = JSONObject(assetIndexFile.readText(Charsets.UTF_8))
        val objects = indexJson.optJSONObject("objects")
            ?: throw InstallException("Índice de assets inválido.")
        val assetTasks = mutableListOf<DownloadTask>()
        val keys = objects.keys()
        while (keys.hasNext()) {
            val logicalName = keys.next()
            val item = objects.getJSONObject(logicalName)
            val hash = item.getString("hash").lowercase()
            if (!hash.matches(Regex("""[a-f0-9]{40}"""))) {
                throw InstallException("Hash de asset inválido.")
            }
            val objectFile = safeChild(File(gameDirectory, "assets/objects"), "${hash.substring(0, 2)}/$hash")
            assetTasks += DownloadTask(
                "https://resources.download.minecraft.net/${hash.substring(0, 2)}/$hash",
                objectFile,
                hash,
                item.optLong("size", -1L).coerceAtMost(MAX_FILE_BYTES)
            )
        }
        downloadTasks(assetTasks, onProgress)

        return InstallResult(
            versionId = versionId,
            versionDirectory = versionDirectory,
            clientJar = clientJar,
            assetIndexId = assetIndexId,
            downloadedFiles = tasks.size + assetTasks.size
        )
    }

    private data class DownloadTask(
        val url: String,
        val destination: File,
        val sha1: String?,
        val expectedSize: Long
    )

    private fun downloadTasks(allTasks: List<DownloadTask>, onProgress: (Progress) -> Unit) {
        // O índice de assets do Minecraft repete o mesmo hash em vários nomes lógicos. Sem remover
        // as repetições, duas threads baixavam o mesmo destino ao mesmo tempo e uma delas perdia o
        // arquivo temporário (ENOENT) quando a outra terminava.
        val tasks = allTasks.distinctBy { it.destination.absolutePath }
        val completed = AtomicInteger(0)
        val pool = Executors.newFixedThreadPool(DOWNLOAD_THREADS)
        try {
            val futures = tasks.map { task ->
                pool.submit {
                    if (!isValidExisting(task)) download(task)
                    val count = completed.incrementAndGet()
                    onProgress(Progress(count, tasks.size, task.destination.name))
                }
            }
            futures.forEach { future ->
                try {
                    future.get()
                } catch (error: Exception) {
                    futures.forEach { it.cancel(true) }
                    val cause = error.cause ?: error
                    throw InstallException(cause.message ?: "Falha ao baixar arquivos do Minecraft.")
                }
            }
        } finally {
            pool.shutdownNow()
        }
    }

    private fun isValidExisting(task: DownloadTask): Boolean {
        if (!task.destination.isFile) return false
        if (task.expectedSize >= 0 && task.destination.length() != task.expectedSize) return false
        val expected = task.sha1 ?: return task.destination.length() > 0
        return sha1(task.destination) == expected.lowercase()
    }

    private fun download(task: DownloadTask) {
        var lastError: java.io.IOException? = null
        repeat(DOWNLOAD_ATTEMPTS) { attempt ->
            if (Thread.currentThread().isInterrupted) throw InstallException("Download cancelado.")
            try {
                downloadOnce(task)
                return
            } catch (error: java.io.IOException) {
                lastError = error
                if (attempt < DOWNLOAD_ATTEMPTS - 1) {
                    try {
                        Thread.sleep(400L * (attempt + 1))
                    } catch (interrupted: InterruptedException) {
                        Thread.currentThread().interrupt()
                        throw InstallException("Download cancelado.")
                    }
                }
            }
        }
        throw InstallException(
            "Falha ao baixar ${task.destination.name}: ${lastError?.message ?: "erro de rede ou de arquivo"}"
        )
    }

    private fun downloadOnce(task: DownloadTask) {
        val connection = openGetConnection(task.url)
        // Nome temporário único: nunca dois downloads compartilham o mesmo arquivo .part.
        val temporary = File(
            task.destination.parentFile,
            task.destination.name + "." + java.util.UUID.randomUUID().toString().take(8) + ".part"
        )
        try {
            val status = connection.responseCode
            if (status !in 200..299) throw InstallException("Download recusado (HTTP $status).")
            val declaredLength = connection.contentLengthLong
            if (declaredLength > MAX_FILE_BYTES || task.expectedSize > MAX_FILE_BYTES) {
                throw InstallException("Arquivo excede o limite de tamanho permitido.")
            }
            task.destination.parentFile?.let {
                // createDirectories não falha se outra thread criar a mesma pasta ao mesmo tempo.
                java.nio.file.Files.createDirectories(it.toPath())
            }
            var total = 0L
            connection.inputStream.use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        if (Thread.currentThread().isInterrupted) throw InstallException("Download cancelado.")
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_FILE_BYTES) throw InstallException("Download excedeu o limite permitido.")
                        output.write(buffer, 0, read)
                    }
                    output.fd.sync()
                }
            }
            if (task.expectedSize >= 0 && total != task.expectedSize) {
                throw InstallException("Tamanho do arquivo baixado não confere.")
            }
            if (task.sha1 != null && sha1(temporary) != task.sha1.lowercase()) {
                throw InstallException("A verificação SHA-1 do arquivo falhou.")
            }
            if (task.destination.exists() && !task.destination.delete()) {
                throw InstallException("Não foi possível substituir arquivo antigo.")
            }
            if (!temporary.renameTo(task.destination)) throw InstallException("Não foi possível finalizar o arquivo.")
        } finally {
            connection.disconnect()
            temporary.delete()
        }
    }

    private fun getJson(address: String): JSONObject {
        val connection = openGetConnection(address)
        try {
            if (connection.responseCode !in 200..299) throw InstallException("Falha ao consultar metadados oficiais.")
            val bytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > MAX_METADATA_BYTES) throw InstallException("Metadados excederam o limite permitido.")
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            return JSONObject(bytes.toString(Charsets.UTF_8))
        } finally {
            connection.disconnect()
        }
    }

    private fun openGetConnection(address: String): HttpURLConnection {
        var current = URL(requireAllowedUrl(address))
        repeat(MAX_REDIRECTS + 1) { attempt ->
            val connection = connectionFactory(current)
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = false
            val status = connection.responseCode
            if (status !in REDIRECT_CODES) return connection
            val location = connection.getHeaderField("Location")
            connection.disconnect()
            if (attempt == MAX_REDIRECTS || location.isNullOrBlank()) {
                throw InstallException("Redirecionamento de download inválido ou excessivo.")
            }
            current = URL(current, location)
            requireAllowedUrl(current.toString())
        }
        throw InstallException("Não foi possível abrir a origem oficial do Minecraft.")
    }

    private fun isAllowedByRules(rules: org.json.JSONArray?): Boolean {
        if (rules == null) return true
        var allowed = false
        for (i in 0 until rules.length()) {
            val rule = rules.optJSONObject(i) ?: continue
            val os = rule.optJSONObject("os")
            val name = os?.optString("name")
            val matches = name == null || name == "linux"
            if (matches) allowed = rule.optString("action") == "allow"
        }
        return allowed
    }

    private fun requireAllowedUrl(address: String): String {
        val url = URL(address)
        require(url.protocol == "https" && url.host.lowercase() in ALLOWED_HOSTS) {
            "Origem de download não autorizada."
        }
        return url.toString()
    }

    private fun safeChild(parent: File, relative: String): File {
        require(relative.isNotBlank() && !relative.startsWith("/") && !relative.contains('\\')) {
            "Caminho de arquivo inválido."
        }
        val root = parent.canonicalFile
        val child = File(root, relative).canonicalFile
        require(child.path.startsWith(root.path + File.separator)) { "Caminho de instalação inseguro." }
        return child
    }

    private fun writeBytes(file: File, bytes: ByteArray) {
        file.parentFile?.let { if (!it.exists() && !it.mkdirs()) throw InstallException("Falha ao criar diretório.") }
        val temporary = File(file.parentFile, file.name + ".part")
        try {
            FileOutputStream(temporary).use { it.write(bytes); it.fd.sync() }
            if (file.exists()) file.delete()
            if (!temporary.renameTo(file)) throw InstallException("Falha ao gravar metadados.")
        } finally {
            temporary.delete()
        }
    }

    private fun sha1(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1")
        file.inputStream().use { input ->
            val buffer = ByteArray(32 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    class InstallException(message: String) : Exception(message)

    companion object {
        const val MANIFEST_URL = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
        private const val CONNECT_TIMEOUT_MS = 15_000
        private const val READ_TIMEOUT_MS = 45_000
        private const val MAX_METADATA_BYTES = 8 * 1024 * 1024
        private const val MAX_FILE_BYTES = 256L * 1024 * 1024
        private const val DOWNLOAD_THREADS = 4
        private const val DOWNLOAD_ATTEMPTS = 3
        /** Uma instalação por vez no processo: girar a tela recria a Activity e permitia tocar duas vezes. */
        private val INSTALL_LOCK = Any()
        private const val MAX_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        private val ALLOWED_HOSTS = setOf(
            "piston-meta.mojang.com",
            "piston-data.mojang.com",
            "launcher.mojang.com",
            "launchermeta.mojang.com",
            "libraries.minecraft.net",
            "resources.download.minecraft.net"
        )
    }
}
