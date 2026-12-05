package com.lunarhavenx.android

import android.content.Context
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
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
 * Installs a curated Android Java runtime into app-private storage.
 * Supports ZIP and TAR.XZ. Call install() from a background dispatcher/thread.
 * Every package must have a pinned SHA-256 and contain bin/java plus release at its selected root.
 */
class JavaRuntimePackageInstaller(context: Context) {
    private val appContext = context.applicationContext

    enum class ArchiveFormat { ZIP, TAR_XZ }

    data class PackageSpec(
        val downloadUrl: String,
        val sha256: String,
        val abi: String,
        val javaMajor: Int,
        val archiveRoot: String,
        val archiveFormat: ArchiveFormat = ArchiveFormat.ZIP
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

        val staging = File(parent, ".java-" + spec.javaMajor + ".staging")
        val archive = File(parent, ".java-" + spec.javaMajor + ".download")
        runCatching { staging.deleteRecursively() }
        runCatching { archive.delete() }

        return try {
            download(spec.downloadUrl, archive)
            if (!sha256(archive).equals(spec.sha256, ignoreCase = true)) {
                return InstallResult.Failure("A verificação SHA-256 do runtime falhou.")
            }
            if (!staging.mkdirs()) {
                return InstallResult.Failure("Não foi possível preparar a instalação temporária.")
            }

            when (spec.archiveFormat) {
                ArchiveFormat.ZIP -> extractZipSafely(archive, staging, spec.archiveRoot)
                ArchiveFormat.TAR_XZ -> extractTarXzSafely(archive, staging, spec.archiveRoot)
            }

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

            val backup = File(parent, ".java-" + spec.javaMajor + ".previous")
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
        if (normalizeArchiveRoot(spec.archiveRoot) == null) return "Raiz do pacote inválida."
        val url = runCatching { URL(spec.downloadUrl.trim()) }.getOrNull()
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
                if (code !in 200..299) throw IllegalStateException("Download HTTP " + code + ".")
                if (connection.contentLengthLong > MAX_DOWNLOAD_BYTES) {
                    throw IllegalStateException("Pacote excede o limite permitido.")
                }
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
        val root = normalizeArchiveRoot(archiveRoot) ?: throw IllegalStateException("Raiz ZIP inválida.")
        val canonicalRoot = staging.canonicalFile
        var extractedBytes = 0L
        var entryCount = 0
        var foundRelease = false
        var foundJava = false
        ZipInputStream(BufferedInputStream(FileInputStream(archive))).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (++entryCount > MAX_ARCHIVE_ENTRIES) throw IllegalStateException("ZIP contém entradas demais.")
                val name = normalizeArchivePath(entry.name)
                    ?: throw IllegalStateException("Caminho inseguro no ZIP.")
                val relative = stripArchiveRoot(name, root)
                if (relative == null || relative.isEmpty()) {
                    zip.closeEntry()
                    continue
                }
                val output = safeOutputFile(staging, canonicalRoot, relative)
                if (entry.isDirectory) {
                    if (!output.exists() && !output.mkdirs()) throw IllegalStateException("Falha ao criar diretório.")
                } else {
                    output.parentFile?.let {
                        if (!it.exists() && !it.mkdirs()) throw IllegalStateException("Falha ao criar pasta.")
                    }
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

    private fun extractTarXzSafely(archive: File, staging: File, archiveRoot: String) {
        val root = normalizeArchiveRoot(archiveRoot) ?: throw IllegalStateException("Raiz TAR.XZ inválida.")
        val canonicalRoot = staging.canonicalFile
        var extractedBytes = 0L
        var entryCount = 0
        var foundRelease = false
        var foundJava = false
        XZCompressorInputStream(BufferedInputStream(FileInputStream(archive))).use { xz ->
            TarArchiveInputStream(xz).use { tar ->
                while (true) {
                    val entry = tar.nextEntry ?: break
                    if (++entryCount > MAX_ARCHIVE_ENTRIES) {
                        throw IllegalStateException("TAR.XZ contém entradas demais.")
                    }
                    if (!entry.isFile && !entry.isDirectory) {
                        throw IllegalStateException("Links e tipos especiais não são permitidos no TAR.XZ.")
                    }
                    val name = normalizeArchivePath(entry.name)
                        ?: throw IllegalStateException("Caminho inseguro no TAR.XZ.")
                    val relative = stripArchiveRoot(name, root)
                    if (relative == null || relative.isEmpty()) continue
                    val output = safeOutputFile(staging, canonicalRoot, relative)
                    if (entry.isDirectory) {
                        if (!output.exists() && !output.mkdirs()) {
                            throw IllegalStateException("Falha ao criar diretório.")
                        }
                    } else {
                        output.parentFile?.let {
                            if (!it.exists() && !it.mkdirs()) throw IllegalStateException("Falha ao criar pasta.")
                        }
                        BufferedOutputStream(FileOutputStream(output)).use { out ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            var entryBytes = 0L
                            while (true) {
                                val count = tar.read(buffer)
                                if (count < 0) break
                                entryBytes += count
                                extractedBytes += count
                                if (entryBytes > MAX_SINGLE_ENTRY_BYTES || extractedBytes > MAX_EXTRACTED_BYTES) {
                                    throw IllegalStateException("Runtime descompactado excede o limite permitido.")
                                }
                                out.write(buffer, 0, count)
                            }
                        }
                        if (relative == "release") foundRelease = true
                        if (relative == "bin/java") foundJava = true
                    }
                }
            }
        }
        if (!foundRelease || !foundJava) {
            throw IllegalStateException("Pacote incompleto: release ou bin/java ausente.")
        }
    }

    private fun safeOutputFile(staging: File, canonicalRoot: File, relative: String): File {
        val output = File(staging, relative)
        val canonical = output.canonicalFile
        if (canonical != canonicalRoot && !canonical.path.startsWith(canonicalRoot.path + File.separator)) {
            throw IllegalStateException("Entrada do arquivo fora do diretório temporário.")
        }
        return output
    }

    private fun stripArchiveRoot(name: String, root: String): String? {
        if (root.isEmpty()) return name
        if (name == root) return ""
        if (!name.startsWith(root + "/")) return null
        return name.removePrefix(root + "/")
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
        private const val MAX_SINGLE_ENTRY_BYTES = 1_500L * 1024L * 1024L
        private const val MAX_ARCHIVE_ENTRIES = 200_000

        internal fun isAllowedRuntimeHost(host: String): Boolean {
            val normalized = host.lowercase(Locale.ROOT)
            return normalized == "github.com" ||
                normalized == "objects.githubusercontent.com" ||
                normalized == "release-assets.githubusercontent.com"
        }

        internal fun isSafeArchivePath(path: String): Boolean =
            path.isNotBlank() && normalizeArchivePath(path) != null

        private fun normalizeArchiveRoot(path: String): String? =
            if (path.isBlank()) "" else normalizeArchivePath(path)

        private fun normalizeArchivePath(path: String): String? {
            val normalized = path.replace('\\', '/')
            if (normalized.isBlank() || normalized.startsWith("/") ||
                Regex("^[A-Za-z]:").containsMatchIn(normalized)
            ) return null
            val safeParts = mutableListOf<String>()
            for (part in normalized.split('/')) {
                when (part) {
                    "", "." -> if (safeParts.isNotEmpty() && part == ".") return null
                    ".." -> return null
                    else -> safeParts += part
                }
            }
            return safeParts.joinToString("/")
        }
    }
}
