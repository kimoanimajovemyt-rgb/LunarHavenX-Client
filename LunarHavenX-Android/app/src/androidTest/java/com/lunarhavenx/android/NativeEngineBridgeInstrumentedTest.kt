package com.lunarhavenx.android

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lunarhavenx.engine.NativeEngineBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeEngineBridgeInstrumentedTest {
    @Test
    fun jniLibraryLoadsAndReportsTheRunningAbi() {
        assertTrue("LunarHavenX JNI library did not load: ${NativeEngineBridge.loadError}", NativeEngineBridge.isLoaded)
        assertEquals("LunarHavenX-JNI-bridge-0.1.0", NativeEngineBridge.version)
        assertTrue(Build.SUPPORTED_ABIS.contains(NativeEngineBridge.processAbi))
    }

    @Test
    fun jvmBootstrapRemainsDisabledUntilUpstreamEngineIsIntegrated() {
        assertTrue(NativeEngineBridge.isLoaded)
        assertFalse(NativeEngineBridge.hasJvmBootstrap)
    }
}