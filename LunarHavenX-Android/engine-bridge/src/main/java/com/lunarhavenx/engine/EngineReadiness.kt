package com.lunarhavenx.engine

import java.io.File

/**
 * Fail-closed preflight for the Android Minecraft engine.
 *
 * The bridge is deliberately not considered launch-capable until the Android
 * JNI engine, official client JAR, and a validated Java runtime are present.
 * This probe does not start a JVM and never handles account tokens.
 */
enum class EngineBlocker {
    UNSUPPORTED_ABI,
    NATIVE_BRIDGE_MISSING,
    CLIENT_JAR_MISSING,
    JAVA_RUNTIME_MISSING
}

data class EngineReadiness(
    val blockers: Set<EngineBlocker>
) {
    val canLaunch: Boolean
        get() = blockers.isEmpty()
}

object EngineReadinessProbe {
    private val supportedAbis = setOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")

    /**
     * Amethyst/Pojav's Android NDK target exports libpojavexec.so.
     * The file must be packaged for the current process ABI, not downloaded
     * from an arbitrary source at runtime.
     */
    fun inspect(
        nativeLibraryDirectory: File,
        clientJar: File,
        runtimeHome: File,
        abi: String?
    ): EngineReadiness {
        val blockers = linkedSetOf<EngineBlocker>()

        if (abi == null || abi !in supportedAbis) {
            blockers += EngineBlocker.UNSUPPORTED_ABI
        }

        if (!File(nativeLibraryDirectory, "libpojavexec.so").isFile) {
            blockers += EngineBlocker.NATIVE_BRIDGE_MISSING
        }

        if (!clientJar.isFile || clientJar.length() <= 0L) {
            blockers += EngineBlocker.CLIENT_JAR_MISSING
        }

        if (!runtimeHome.isDirectory || !File(runtimeHome, "release").isFile) {
            blockers += EngineBlocker.JAVA_RUNTIME_MISSING
        }

        return EngineReadiness(blockers)
    }
}
