package com.lunarhavenx.engine

import com.oracle.dalvik.VMLauncher
import java.io.File

/**
 * Narrow adapter for the JNI entry point exposed by the pinned Amethyst source.
 *
 * The caller must invoke launch() from a dedicated background/game thread.
 * Arguments are never logged because a Minecraft command line can contain
 * short-lived authentication material.
 */
enum class JvmBootstrapBlocker {
    INVALID_ARGUMENTS,
    ENGINE_LIBRARY_MISSING,
    ENGINE_LIBRARY_LOAD_FAILED,
    JNI_ENTRYPOINT_MISSING,
    NATIVE_LAUNCH_FAILED
}

data class JvmBootstrapResult(
    val exitCode: Int? = null,
    val blocker: JvmBootstrapBlocker? = null
) {
    val returnedFromJvm: Boolean
        get() = blocker == null && exitCode != null
}

object AmethystJvmBootstrap {
    fun launch(args: Array<String>, nativeLibraryDirectory: File): JvmBootstrapResult {
        if (args.isEmpty() || args.any { it.isBlank() }) {
            return JvmBootstrapResult(blocker = JvmBootstrapBlocker.INVALID_ARGUMENTS)
        }

        val engineLibrary = File(nativeLibraryDirectory, "libpojavexec.so")
        if (!engineLibrary.isFile || engineLibrary.length() <= 0L) {
            return JvmBootstrapResult(blocker = JvmBootstrapBlocker.ENGINE_LIBRARY_MISSING)
        }

        try {
            System.load(engineLibrary.absolutePath)
        } catch (_: UnsatisfiedLinkError) {
            return JvmBootstrapResult(blocker = JvmBootstrapBlocker.ENGINE_LIBRARY_LOAD_FAILED)
        } catch (_: SecurityException) {
            return JvmBootstrapResult(blocker = JvmBootstrapBlocker.ENGINE_LIBRARY_LOAD_FAILED)
        }

        return try {
            // A return value is the JVM process exit status, not proof that a
            // Minecraft window appeared or that the game reached its menu.
            JvmBootstrapResult(exitCode = VMLauncher.launchJVM(args))
        } catch (_: UnsatisfiedLinkError) {
            JvmBootstrapResult(blocker = JvmBootstrapBlocker.JNI_ENTRYPOINT_MISSING)
        } catch (_: LinkageError) {
            JvmBootstrapResult(blocker = JvmBootstrapBlocker.NATIVE_LAUNCH_FAILED)
        }
    }
}
