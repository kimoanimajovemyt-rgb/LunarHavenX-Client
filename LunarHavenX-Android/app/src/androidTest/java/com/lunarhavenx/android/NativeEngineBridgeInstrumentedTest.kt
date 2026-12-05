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
        assertEquals("LunarHavenX-JNI-bridge-0.3.0", NativeEngineBridge.version)
        assertTrue(NativeEngineBridge.processAbi?.let { Build.SUPPORTED_ABIS.contains(it) } == true)
    }

    @Test
    fun nativeSurfaceBridgeReportsNoWindowBeforeAttachment() {
        assertTrue(NativeEngineBridge.isLoaded)
        NativeEngineBridge.detachSurface()
        assertEquals(0, NativeEngineBridge.surfaceWidth)
        assertEquals(0, NativeEngineBridge.surfaceHeight)
    }

    @Test
    fun linkedSdl3LibraryReportsThePinnedVersionBeforeInitialization() {
        assertTrue(NativeEngineBridge.isLoaded)
        assertEquals("SDL3 3.4.12 (3004012)", 3004012, NativeEngineBridge.sdl3Version)
    }

    @Test
    fun sdl3NativeRuntimeIsPackagedAndExportsRequiredEntryPoints() {
        assertTrue(NativeEngineBridge.isLoaded)
        assertTrue(
            "Pinned SDL3 native runtime or SDL_Init/SDL_Quit symbols are missing",
            NativeEngineBridge.hasSdl3Runtime
        )
    }

    @Test
    fun nativeSdlMainEntryPointRemainsAbsentUntilEngineBootstrapIsImplemented() {
        assertTrue(NativeEngineBridge.isLoaded)
        assertFalse("SDL_main must not be reported until a real SDL host entry point exists", NativeEngineBridge.hasSdlMain)
    }

    @Test
    fun jvmBootstrapRemainsDisabledUntilUpstreamEngineIsIntegrated() {
        assertTrue(NativeEngineBridge.isLoaded)
        assertFalse(NativeEngineBridge.hasJvmBootstrap)
    }
}
