package com.lunarhavenx.android

import android.content.Context
import android.os.Build
import java.io.File

/**
 * Detects and validates app-private Java runtimes for the future game launch service.
 *
 * This class deliberately does not download or execute a JVM yet. A runtime is considered
 * installed only when its release metadata and executable are present and match the device ABI.
 */
object JavaRuntimeManager {
    const val ABI_ARM64 = "arm64-v8a"
    const val ABI_ARM32 = "armeabi-v7a"

    data class RuntimeInfo(
        val javaHome: File,
        val javaExecutable: File,
        val abi: String,
        val javaMajor: Int,
        val javaVersion: String
    )

    data class RuntimeCheck(
        val installed: Boolean,
        val info: RuntimeInfo? = null,
        val reason: String? = null
    )

    fun preferredAbi(supportedAbis: List<String>): String? = when {
        ABI_ARM64 in supportedAbis -> ABI_ARM64
        ABI_ARM32 in supportedAbis -> ABI_ARM32
        else -> supportedAbis.firstOrNull()
    }

    fun deviceAbi(): String? = preferredAbi(Build.SUPPORTED_ABIS.toList())

    /**
     * Uses the official version manifest's javaVersion.majorVersion when available.
     * The fallback covers common release families, including Java 25 from 26.1 onward.
     * Snapshot builds should pass their manifest-provided major version.
     */
    fun requiredJavaMajor(versionId: String, manifestMajor: Int? = null): Int {
        if (manifestMajor != null && manifestMajor >= 8) return manifestMajor
        val parts = Regex("""^(\\d+)\\.(\\d+)(?:\\.(\\d+))?""")
            .find(versionId.trim())
            ?.groupValues
            ?: return 21

        val first = parts[1].toIntOrNull() ?: return 21
        val second = parts[2].toIntOrNull() ?: return 21
        val third = parts.getOrNull(3)?.toIntOrNull() ?: 0

        return when {
            first >= 26 -> 25
            first == 1 && second >= 20 && (second > 20 || third >= 5) -> 21
            first == 1 && second >= 18 -> 17
            first == 1 && second == 17 -> 16
            first == 1 && second >= 12 -> 8
            else -> 8
        }
    }

    fun runtimeHome(context: Context, abi: String, javaMajor: Int): File {
        require(abi.matches(Regex("""[A-Za-z0-9_-]+"""))) { "ABI inválida." }
        require(javaMajor >= 8) { "Versão Java inválida." }
        return File(context.filesDir, "java-runtimes/$abi/java-$javaMajor")
    }

    fun inspect(javaHome: File, expectedAbi: String, minimumMajor: Int): RuntimeCheck {
        val executable = File(javaHome, "bin/java")
        val releaseFile = File(javaHome, "release")
        if (!javaHome.isDirectory) return RuntimeCheck(false, reason = "Diretório do runtime ausente.")
        if (!releaseFile.isFile) return RuntimeCheck(false, reason = "Metadados release ausentes.")
        if (!executable.isFile || !executable.canExecute()) {
            return RuntimeCheck(false, reason = "Executável Java ausente ou sem permissão.")
        }

        val release = runCatching { releaseFile.readText() }
            .getOrElse { return RuntimeCheck(false, reason = "Não foi possível ler os metadados.") }
        val version = Regex("""(?m)^JAVA_VERSION="([^"]+)"$""")
            .find(release)?.groupValues?.getOrNull(1)
            ?: return RuntimeCheck(false, reason = "JAVA_VERSION não encontrado.")

        val major = parseJavaMajor(version)
            ?: return RuntimeCheck(false, reason = "Versão Java não reconhecida.")
        val arch = Regex("""(?m)^OS_ARCH="([^"]+)"$""")
            .find(release)?.groupValues?.getOrNull(1)?.lowercase()

        val architectureMatches = when (expectedAbi) {
            ABI_ARM64 -> arch == "aarch64" || arch == "arm64"
            ABI_ARM32 -> arch == "arm" || arch == "arm32"
            else -> arch != null
        }
        if (!architectureMatches) {
            return RuntimeCheck(false, reason = "Arquitetura do runtime não corresponde ao aparelho.")
        }
        if (major < minimumMajor) {
            return RuntimeCheck(false, reason = "Java $minimumMajor ou superior é necessário.")
        }

        return RuntimeCheck(
            installed = true,
            info = RuntimeInfo(javaHome, executable, expectedAbi, major, version)
        )
    }

    fun parseJavaMajor(version: String): Int? {
        val normalized = version.trim()
        val match = Regex("""^(?:1\\.)?(\\d+)""").find(normalized) ?: return null
        return match.groupValues[1].toIntOrNull()
    }
}
