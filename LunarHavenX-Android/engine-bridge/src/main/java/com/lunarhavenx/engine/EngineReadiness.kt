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
    SDL3_RUNTIME_MISSING,
    SDL3_EVENT_API_MISSING,
    SDL3_ANDROID_GLUE_MISSING,
    SDL3_HOST_NOT_INTEGRATED,
    SDL_MAIN_ENTRY_MISSING,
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
        nativeBootstrapAvailable: Boolean = NativeEngineBridge.hasJvmBootstrap,
        sdlRuntimeAvailable: Boolean = NativeEngineBridge.hasSdl3Runtime,
        sdlEventApiAvailable: Boolean = NativeEngineBridge.hasSdl3EventApi,
        sdlAndroidGlueAvailable: Boolean = Sdl3AndroidGlueProbe.isAvailable(),
        sdlHostIntegrated: Boolean = false,
        sdlMainAvailable: Boolean = NativeEngineBridge.hasSdlMain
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
        if (!sdlRuntimeAvailable) blockers += EngineBlocker.SDL3_RUNTIME_MISSING
        if (!sdlEventApiAvailable) blockers += EngineBlocker.SDL3_EVENT_API_MISSING
        if (!sdlAndroidGlueAvailable) blockers += EngineBlocker.SDL3_ANDROID_GLUE_MISSING
        // The presence of SDLActivity is not proof that its Activity lifecycle,
        // native window, and game bootstrap are connected to this application.
        if (!sdlHostIntegrated) blockers += EngineBlocker.SDL3_HOST_NOT_INTEGRATED
        // SDLActivity calls SDL_main from the last library in getLibraries().
        if (!sdlMainAvailable) blockers += EngineBlocker.SDL_MAIN_ENTRY_MISSING
        if (!clientJar.isFile || clientJar.length() <= 0L) {
            blockers += EngineBlocker.CLIENT_JAR_MISSING
        }
        if (!runtimeHome.isDirectory || !File(runtimeHome, "release").isFile) {
            blockers += EngineBlocker.JAVA_RUNTIME_MISSING
        }
        return EngineReadiness(blockers)
    }
}


/**
 * Presence check only: finding SDLActivity does not mean the SDL Android host
 * is initialized or attached to our Activity/Surface lifecycle.
 */
object Sdl3AndroidGlueProbe {
    fun isAvailable(classLoader: ClassLoader = Sdl3AndroidGlueProbe::class.java.classLoader!!): Boolean =
        runCatching {
            Class.forName("org.libsdl.app.SDLActivity", false, classLoader)
        }.isSuccess
}
