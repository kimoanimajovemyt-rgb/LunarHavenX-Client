/*
 * LunarHavenX portable instance importer.
 * Android SAF bridge for the .lhxpack format.
 * Derived launcher integration remains subject to the upstream GPL-3.0 notices.
 */
package com.lunarhavenx.android

import android.content.ContentResolver
import android.net.Uri
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.file.Files
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream

object LunarHavenXPackageImporter {
    data class Result(val name: String, val minecraftVersion: String, val loader: String, val files: Int, val skippedFiles: Int, val bytes: Long)

    private const val MAX_ENTRIES = 20_001
    private const val MAX_FILE_BYTES = 2L * 1024 * 1024 * 1024
    private const val MAX_TOTAL_BYTES = 8L * 1024 * 1024 * 1024
    private const val BUFFER_SIZE = 64 * 1024

    fun importFromSaf(resolver: ContentResolver, uri: Uri, gameHome: File): Result {
        if (!gameHome.exists() && !gameHome.mkdirs()) error("Não foi possível preparar a pasta do Minecraft.")
        require(gameHome.isDirectory) { "A pasta do Minecraft não é válida." }

        val stage = File(gameHome, ".lhx-import-${UUID.randomUUID()}")
        check(stage.mkdir()) { "Não foi possível criar a área temporária de importação." }
        val payloadRoot = File(stage, "payload")
        check(payloadRoot.mkdir()) { "Não foi possível criar a área de arquivos." }
        var committed = false
        try {
            val input = resolver.openInputStream(uri) ?: error("Não foi possível abrir o arquivo selecionado.")
            val parsed = input.use { extractAndValidate(it, payloadRoot) }
            val stagedFiles = payloadRoot.walkTopDown().filter { it.isFile }.toList()
            require(stagedFiles.size == parsed.expectedCount) { "O pacote está incompleto." }

            val destinations = mutableListOf<Pair<File, File>>()
            var skippedFiles = 0
            val canonicalRoot = gameHome.canonicalFile
            stagedFiles.forEach { file ->
                val relative = file.relativeTo(payloadRoot).invariantSeparatorsPath
                val target = File(gameHome, relative).canonicalFile
                require(target.path.startsWith(canonicalRoot.path + File.separator)) { "Caminho de destino inválido." }
                var parent = target.parentFile
                var blockedByFile = false
                while (parent != null && parent != canonicalRoot) {
                    if (parent.exists() && !parent.isDirectory) blockedByFile = true
                    parent = parent.parentFile
                }
                if (target.exists() || blockedByFile) {
                    // Preserve the user's existing files and settings; never overwrite.
                    skippedFiles++
                } else {
                    destinations += file to target
                }
            }

            val moved = mutableListOf<File>()
            val createdDirs = mutableListOf<File>()
            try {
                destinations.forEach { (source, target) ->
                    val missing = mutableListOf<File>()
                    var parent = target.parentFile
                    while (parent != null && parent != gameHome.canonicalFile && !parent.exists()) {
                        missing += parent
                        parent = parent.parentFile
                    }
                    missing.asReversed().forEach { dir ->
                        if (!dir.exists()) {
                            check(dir.mkdir()) { "Não foi possível criar uma pasta de destino." }
                            createdDirs += dir
                        }
                    }
                    Files.move(source.toPath(), target.toPath())
                    moved += target
                }
            } catch (failure: Exception) {
                moved.asReversed().forEach { it.delete() }
                createdDirs.asReversed().forEach { it.delete() }
                throw failure
            }
            committed = true
            return Result(parsed.name, parsed.minecraftVersion, parsed.loader, moved.size, skippedFiles, parsed.totalBytes)
        } finally {
            if (!committed) stage.deleteRecursively() else stage.deleteRecursively()
        }
    }

    private data class Parsed(val name: String, val minecraftVersion: String, val loader: String, val expectedCount: Int, val totalBytes: Long)

    private fun extractAndValidate(source: InputStream, payloadRoot: File): Parsed {
        ZipInputStream(BufferedInputStream(source)).use { zip ->
            val first = zip.nextEntry ?: error("Arquivo ZIP vazio.")
            require(first.name == "manifest.json" && !first.isDirectory) { "O manifesto deve ser a primeira entrada do .lhxpack." }
            val manifestBytes = readBounded(zip, 1024 * 1024)
            val manifest = JSONObject(String(manifestBytes, Charsets.UTF_8))
            require(manifest.optString("format") == "lhxpack") { "Formato de pacote desconhecido." }
            require(manifest.optInt("formatVersion", -1) == 1) { "Versão do formato .lhxpack não suportada." }

            val instance = manifest.getJSONObject("instance")
            val name = instance.getString("name").take(80)
            val minecraftVersion = instance.getString("minecraftVersion")
            val loader = instance.optString("loader", "other")
            require(name.isNotBlank() && minecraftVersion.isNotBlank()) { "Metadados da instalação inválidos." }
            require(loader in setOf("vanilla", "fabric", "forge", "neoforge", "other")) { "Loader não suportado." }

            val payload = manifest.getJSONArray("payload")
            require(payload.length() in 1..20_000) { "Lista de arquivos inválida." }
            val expected = linkedMapOf<String, Pair<Long, String>>()
            var declaredTotal = 0L
            for (i in 0 until payload.length()) {
                val item = payload.getJSONObject(i)
                val path = safeRelativePath(item.getString("path"))
                val size = item.getLong("size")
                val hash = item.getString("sha256").lowercase()
                require(size in 0..MAX_FILE_BYTES && hash.matches(Regex("[a-f0-9]{64}"))) { "Metadados de arquivo inválidos." }
                require(expected.put(path, size to hash) == null) { "Caminho duplicado no manifesto." }
                declaredTotal = Math.addExact(declaredTotal, size)
                require(declaredTotal <= MAX_TOTAL_BYTES) { "Pacote excede o limite total de 8 GB." }
            }

            val seen = mutableSetOf<String>()
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(BUFFER_SIZE)
            var entries = 1
            var actualTotal = 0L
            var entry = zip.nextEntry
            while (entry != null) {
                entries++
                require(entries <= MAX_ENTRIES) { "O pacote contém entradas demais." }
                require(!entry.isDirectory) { "Pastas explícitas não são permitidas no pacote." }
                require(entry.name.startsWith("payload/")) { "Entrada inesperada no pacote." }
                val relative = safeRelativePath(entry.name.removePrefix("payload/"))
                val metadata = expected[relative] ?: error("Arquivo não declarado no manifesto: $relative")
                require(seen.add(relative)) { "Arquivo duplicado no pacote: $relative" }

                val outFile = File(payloadRoot, relative)
                val canonicalRoot = payloadRoot.canonicalFile
                val canonicalFile = outFile.canonicalFile
                require(canonicalFile.path.startsWith(canonicalRoot.path + File.separator)) { "Tentativa de escapar da pasta de importação." }
                val parent = outFile.parentFile ?: error("Pasta temporária inválida.")\n                if (!parent.exists()) check(parent.mkdirs()) { "Não foi possível criar uma pasta temporária." }
                digest.reset()
                var fileBytes = 0L
                outFile.outputStream().buffered(BUFFER_SIZE).use { out ->
                    while (true) {
                        val count = zip.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        fileBytes = Math.addExact(fileBytes, count.toLong())
                        actualTotal = Math.addExact(actualTotal, count.toLong())
                        require(fileBytes <= MAX_FILE_BYTES && actualTotal <= MAX_TOTAL_BYTES) { "O pacote ultrapassa os limites de tamanho." }
                        digest.update(buffer, 0, count)
                        out.write(buffer, 0, count)
                    }
                }
                require(fileBytes == metadata.first) { "Tamanho inválido para $relative." }
                val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
                require(actualHash == metadata.second) { "A verificação SHA-256 falhou para $relative." }
                zip.closeEntry()
                entry = zip.nextEntry
            }
            require(seen.size == expected.size) { "Faltam arquivos declarados no pacote." }
            require(actualTotal == declaredTotal) { "O tamanho total não corresponde ao manifesto." }
            return Parsed(name, minecraftVersion, loader, seen.size, actualTotal)
        }
    }

    private fun safeRelativePath(path: String): String {
        require(path.isNotBlank() && path.length <= 1024) { "Caminho de arquivo inválido." }
        require(!path.startsWith("/") && !path.startsWith("\\") && !path.contains('\\') && !path.contains(':') && !path.contains('\u0000')) {
            "Caminho absoluto ou inválido no pacote."
        }
        val parts = path.split('/')
        require(parts.all { it.isNotBlank() && it != "." && it != ".." }) { "Caminho inseguro no pacote." }
        return parts.joinToString("/")
    }

    private fun readBounded(input: InputStream, maxBytes: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= maxBytes) { "Manifesto muito grande." }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }
}
