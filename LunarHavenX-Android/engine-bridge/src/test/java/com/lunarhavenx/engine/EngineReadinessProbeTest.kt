package com.lunarhavenx.engine

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineReadinessProbeTest {
    @Test
    fun missingNativeEngineLibrariesAlwaysBlockLaunch() {
        val root = createTempDir(prefix = "lhx-engine-test")
        try {
            val nativeDir = File(root, "lib").apply { mkdirs() }
            val gameJar = File(root, "1.8.9.jar").apply { writeText("client") }
            val runtime = File(root, "runtime").apply {
                mkdirs()
                File(this, "release").writeText("JAVA_VERSION=1.8.0")
            }
            val result = EngineReadinessProbe.inspect(nativeDir, gameJar, runtime, "arm64-v8a", false, false)
            assertFalse(result.canLaunch)
            assertTrue(result.blockers.contains(EngineBlocker.LUNARHAVENX_JNI_MISSING))
            assertTrue(result.blockers.contains(EngineBlocker.AMETHYST_ENGINE_MISSING))
            assertTrue(result.blockers.contains(EngineBlocker.ENGINE_BOOTSTRAP_MISSING))
        } finally { root.deleteRecursively() }
    }

    @Test
    fun absentJvmBootstrapBlocksEvenWhenOtherFilesExist() {
        val root = createTempDir(prefix = "lhx-engine-test")
        try {
            val nativeDir = File(root, "lib").apply {
                mkdirs()
                File(this, "liblunarhavenx_engine.so").writeBytes(byteArrayOf(1))
                File(this, "libpojavexec.so").writeBytes(byteArrayOf(1))
            }
            val gameJar = File(root, "1.8.9.jar").apply { writeText("client") }
            val runtime = File(root, "runtime").apply {
                mkdirs()
                File(this, "release").writeText("JAVA_VERSION=1.8.0")
            }
            val result = EngineReadinessProbe.inspect(nativeDir, gameJar, runtime, "arm64-v8a", true, false)
            assertFalse(result.canLaunch)
            assertTrue(result.blockers.contains(EngineBlocker.ENGINE_BOOTSTRAP_MISSING))
        } finally { root.deleteRecursively() }
    }

    @Test
    fun missingSdl3RuntimeEventApiAndAndroidGlueBlockLaunch() {
        val root = createTempDir(prefix = "lhx-sdl-test")
        try {
            val nativeDir = File(root, "lib").apply {
                mkdirs()
                File(this, "liblunarhavenx_engine.so").writeBytes(byteArrayOf(1))
                File(this, "libpojavexec.so").writeBytes(byteArrayOf(1))
            }
            val gameJar = File(root, "1.8.9.jar").apply { writeText("client") }
            val runtime = File(root, "runtime").apply {
                mkdirs()
                File(this, "release").writeText("JAVA_VERSION=1.8.0")
            }
            val result = EngineReadinessProbe.inspect(
                nativeDir, gameJar, runtime, "arm64-v8a",
                jniLoaded = true,
                nativeBootstrapAvailable = true,
                sdlRuntimeAvailable = false,
                sdlEventApiAvailable = false,
                sdlAndroidGlueAvailable = false
            )
            assertFalse(result.canLaunch)
            assertTrue(result.blockers.contains(EngineBlocker.SDL3_RUNTIME_MISSING))
            assertTrue(result.blockers.contains(EngineBlocker.SDL3_EVENT_API_MISSING))
            assertTrue(result.blockers.contains(EngineBlocker.SDL3_ANDROID_GLUE_MISSING))
        } finally { root.deleteRecursively() }
    }

    @Test
    fun launchReadinessRequiresEverySdl3Component() {
        val root = createTempDir(prefix = "lhx-sdl-test")
        try {
            val nativeDir = File(root, "lib").apply {
                mkdirs()
                File(this, "liblunarhavenx_engine.so").writeBytes(byteArrayOf(1))
                File(this, "libpojavexec.so").writeBytes(byteArrayOf(1))
            }
            val gameJar = File(root, "1.8.9.jar").apply { writeText("client") }
            val runtime = File(root, "runtime").apply {
                mkdirs()
                File(this, "release").writeText("JAVA_VERSION=1.8.0")
            }
            val result = EngineReadinessProbe.inspect(
                nativeDir, gameJar, runtime, "arm64-v8a",
                jniLoaded = true,
                nativeBootstrapAvailable = true,
                sdlRuntimeAvailable = true,
                sdlEventApiAvailable = true,
                sdlAndroidGlueAvailable = true,
                sdlMainAvailable = false
            )
            // Bundled SDL classes and native symbols are not enough: the
            // actual SDL Activity/window/game lifecycle must be integrated.
            assertFalse(result.canLaunch)
            assertTrue(result.blockers.contains(EngineBlocker.SDL3_HOST_NOT_INTEGRATED))
            assertTrue(result.blockers.contains(EngineBlocker.SDL_MAIN_ENTRY_MISSING))

            val integrated = EngineReadinessProbe.inspect(
                nativeDir, gameJar, runtime, "arm64-v8a",
                jniLoaded = true,
                nativeBootstrapAvailable = true,
                sdlRuntimeAvailable = true,
                sdlEventApiAvailable = true,
                sdlAndroidGlueAvailable = true,
                sdlHostIntegrated = true,
                sdlMainAvailable = true
            )
            assertTrue(integrated.canLaunch)
        } finally { root.deleteRecursively() }
    }

}