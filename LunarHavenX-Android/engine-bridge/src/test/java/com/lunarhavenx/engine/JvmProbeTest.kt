package com.lunarhavenx.engine

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JvmProbeTest {
    @Test
    fun successIsOnlyReportedWhenTheNativeSideSaysSo() {
        assertTrue(JvmProbe.reportIndicatesSuccess("[7] ok\n--- resultado: OK ---\n"))
        assertFalse(JvmProbe.reportIndicatesSuccess("[3] dlopen(libjvm.so) FALHOU\n--- resultado: FALHOU ---\n"))
        assertFalse(JvmProbe.reportIndicatesSuccess(""))
    }

    @Test
    fun previousLogIsReadBackAfterACrash() {
        val dir = createTempDir("lhx-probe")
        try {
            assertNull(JvmProbe.previousLog(dir))
            JvmProbe.logFile(dir).writeText("[5] criando a JVM...\n")
            assertEquals("[5] criando a JVM...\n", JvmProbe.previousLog(dir))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun missingRuntimeIsReportedWithoutLoadingNativeCode() {
        val dir = createTempDir("lhx-probe")
        try {
            val result = JvmProbe.run(File(dir, "nao-existe"), dir)
            assertFalse(result.ok)
            assertTrue(result.report.contains("nao encontrado"))
        } finally {
            dir.deleteRecursively()
        }
    }
}
