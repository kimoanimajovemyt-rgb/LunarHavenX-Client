package com.lunarhavenx.engine

import java.io.File

/**
 * Fail-closed preflight for the Android Minecraft engine.
 *
 * This probe never starts a JVM and never receives account tokens.
 */
enum class EngineBlocker {
    UNSUPPORTED_ABI,
    LUNARHAVENX_JNI_MISSING,
    AMETHYST_ENGINE_MISSING,
    ENGINE_BOOTSTRAP_MISSING,
    CLIENT_JAR_MISSING,
    JAVA_RUNTIME_MISSING
}

data class EngineReadiness(val blockers: Set<EngineBlocker>) {
    val canLaunch: Boolean get() = blockers.isEmpty()
}

object EngineReadinessProbe {
    private val supportedAbis = setOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")

    fun inspect(
        nativeLibraryDirectory: File,
        clientJar: File,
        runtimeHome: File,
        abi: String?,
        jniLoaded: Boolean = NativeEngineBridge.isLoaded,
        nativeBootstrapAvailable: Boolean = NativeEngineBridge.hasJvmBootstrap
    ): EngineReadiness {
        val blockers = linkedSetOf<EngineBlocker>()

        if (abi == null || abi !in supportedAbis) {
            blockers += EngineBlocker.UNSUPPORTED_ABI
        }
        if (!jniLoaded || !File(nativeLibraryDirectory, "liblunarhavenx_engine.so").isFile) {
            blockers += EngineBlocker.LUNARHAVENX_JNI_MISSING
        }
        if (!File(nativeLibraryDirectory, "libpojavexec.so").isFile) {
            blockers += EngineBlocker.AMETHYST_ENGINE_MISSING
        }
        if (!nativeBootstrapAvailable) {
            blockers += EngineBlocker.ENGINE_BOOTSTRAP_MISSING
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
