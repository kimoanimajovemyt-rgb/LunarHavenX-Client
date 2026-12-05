package com.lunarhavenx.engine

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AmethystJvmBootstrapTest {
    @Test
    fun missingEngineLibraryFailsClosed() {
        val root = createTempDir(prefix = "lhx-amethyst-test")
        try {
            val result = AmethystJvmBootstrap.launch(
                arrayOf("java", "-version"),
                root
            )

            assertFalse(result.returnedFromJvm)
            assertEquals(JvmBootstrapBlocker.ENGINE_LIBRARY_MISSING, result.blocker)
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun emptyArgumentsAreRejectedBeforeNativeCode() {
        val root = createTempDir(prefix = "lhx-amethyst-test")
        try {
            val result = AmethystJvmBootstrap.launch(emptyArray(), root)

            assertFalse(result.returnedFromJvm)
            assertEquals(JvmBootstrapBlocker.INVALID_ARGUMENTS, result.blocker)
        } finally {
            root.deleteRecursively()
        }
    }
}
