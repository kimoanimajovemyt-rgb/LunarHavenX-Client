package com.lunarhavenx.engine

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineReadinessProbeTest {
    @Test
    fun missingNativeBridgeAlwaysBlocksLaunch() {
        val root = createTempDir(prefix = "lhx-engine-test")
        try {
            val nativeDir = File(root, "lib").apply { mkdirs() }
            val gameJar = File(root, "1.8.9.jar").apply { writeText("client") }
            val runtime = File(root, "runtime").apply {
                mkdirs()
                File(this, "release").writeText("JAVA_VERSION=\"1.8.0\"")
            }

            val result = EngineReadinessProbe.inspect(nativeDir, gameJar, runtime, "arm64-v8a")

            assertFalse(result.canLaunch)
            assertTrue(result.blockers.contains(EngineBlocker.NATIVE_BRIDGE_MISSING))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun allRequiredComponentsAreNeededBeforeLaunchIsAllowed() {
        val root = createTempDir(prefix = "lhx-engine-test")
        try {
            val nativeDir = File(root, "lib").apply {
                mkdirs()
                File(this, "libpojavexec.so").writeBytes(byteArrayOf(1))
            }
            val gameJar = File(root, "1.8.9.jar").apply { writeText("client") }
            val runtime = File(root, "runtime").apply {
                mkdirs()
                File(this, "release").writeText("JAVA_VERSION=\"1.8.0\"")
            }

            val result = EngineReadinessProbe.inspect(nativeDir, gameJar, runtime, "arm64-v8a")

            assertTrue(result.canLaunch)
            assertTrue(result.blockers.isEmpty())
        } finally {
            root.deleteRecursively()
        }
    }
}
