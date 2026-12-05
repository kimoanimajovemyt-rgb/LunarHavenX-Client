package com.lunarhavenx.engine

/**
 * Small JNI diagnostic bridge owned by LunarHavenX.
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

    val hasJvmBootstrap: Boolean
        get() = isLoaded && nativeHasJvmBootstrap()

    @JvmStatic private external fun nativeBridgeVersion(): String
    @JvmStatic private external fun nativeProcessAbi(): String
    @JvmStatic private external fun nativeHasJvmBootstrap(): Boolean
}
