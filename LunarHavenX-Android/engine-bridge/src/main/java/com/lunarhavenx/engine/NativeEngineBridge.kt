package com.lunarhavenx.engine

import android.view.Surface

/**
 * JNI and Android native-window bridge owned by LunarHavenX.
 *
 * It deliberately does not launch a JVM. The Amethyst/Pojav Android engine
 * and its audited native libraries must be integrated before that is enabled.
 */
object NativeEngineBridge {
    private val loadResult = runCatching {
        System.loadLibrary("lunarhavenx_engine")
    }

    val isLoaded: Boolean
        get() = loadResult.isSuccess

    val loadError: String?
        get() = loadResult.exceptionOrNull()?.javaClass?.simpleName

    val version: String?
        get() = if (isLoaded) nativeBridgeVersion() else null

    val processAbi: String?
        get() = if (isLoaded) nativeProcessAbi() else null

    /** SDL_GetVersion from the linked SDL3 library; safe before SDL_Init. */
    val sdl3Version: Int
        get() = if (isLoaded) nativeSdl3Version() else 0

    /** True only when SDL3 native symbols are loadable; this does not start SDL. */
    val hasSdl3Runtime: Boolean
        get() = isLoaded && nativeHasSdl3Runtime()

    /**
     * Checks the SDL3 event-queue entry points needed by the future adapter.
     * This is a symbol preflight only; it does not initialize SDL or push events.
     */
    val hasSdl3EventApi: Boolean
        get() = isLoaded && nativeHasSdl3EventApi()

    /** True only if the final SDLActivity library exports the required SDL_main entry point. */
    val hasSdlMain: Boolean
        get() = isLoaded && nativeHasSdlMain()

    /** 0 idle, 1 starting, 2 OpenGL window ready, 3 stopping, 4 stopped, 5 failed. */
    val sdlHostState: Int
        get() = if (isLoaded) nativeSdlHostState() else 5

    val sdlHostError: Int
        get() = if (isLoaded) nativeSdlHostError() else -1

    val hasJvmBootstrap: Boolean
        get() = isLoaded && nativeHasJvmBootstrap()

    /** Acquires an ANativeWindow reference for the current Android Surface. */
    fun attachSurface(surface: Surface): Boolean =
        isLoaded && nativeAttachSurface(surface)

    /** Releases the ANativeWindow reference when Android destroys the Surface. */
    fun detachSurface() {
        if (isLoaded) nativeDetachSurface()
    }

    val hasSurface: Boolean
        get() = isLoaded && nativeHasSurface()

    /** Increases whenever a surface is attached or an existing one is detached. */
    val surfaceGeneration: Long
        get() = if (isLoaded) nativeSurfaceGeneration() else 0L

    val surfaceWidth: Int
        get() = if (isLoaded) nativeSurfaceWidth() else 0

    val surfaceHeight: Int
        get() = if (isLoaded) nativeSurfaceHeight() else 0

    @JvmStatic private external fun nativeBridgeVersion(): String
    @JvmStatic private external fun nativeSdl3Version(): Int
    @JvmStatic private external fun nativeProcessAbi(): String
    @JvmStatic private external fun nativeHasSdl3Runtime(): Boolean
    @JvmStatic private external fun nativeHasSdl3EventApi(): Boolean
    @JvmStatic private external fun nativeHasSdlMain(): Boolean
    @JvmStatic private external fun nativeSdlHostState(): Int
    @JvmStatic private external fun nativeSdlHostError(): Int
    @JvmStatic private external fun nativeHasJvmBootstrap(): Boolean
    @JvmStatic private external fun nativeAttachSurface(surface: Surface): Boolean
    @JvmStatic private external fun nativeDetachSurface()
    @JvmStatic private external fun nativeHasSurface(): Boolean
    @JvmStatic private external fun nativeSurfaceGeneration(): Long
    @JvmStatic private external fun nativeSurfaceWidth(): Int
    @JvmStatic private external fun nativeSurfaceHeight(): Int
}
