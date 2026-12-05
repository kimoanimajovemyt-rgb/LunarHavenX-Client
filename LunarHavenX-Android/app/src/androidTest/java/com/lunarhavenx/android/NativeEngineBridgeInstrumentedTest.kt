package com.lunarhavenx.android

import android.os.Build
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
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
    fun sdlActivityCreatesAnOpenGlWindowAndStopsOnDestroy() {
        assertTrue(NativeEngineBridge.isLoaded)
        assertTrue("SDL_main entry point is missing", NativeEngineBridge.hasSdlMain)
        val scenario = ActivityScenario.launch(LunarHavenXSdlActivity::class.java)
        try {
            val deadline = SystemClock.uptimeMillis() + 15_000L
            while (NativeEngineBridge.sdlHostState != 2 && NativeEngineBridge.sdlHostState != 5 &&
                SystemClock.uptimeMillis() < deadline) {
                SystemClock.sleep(50L)
            }
            assertEquals("SDL host did not create an OpenGL window", 2, NativeEngineBridge.sdlHostState)
        } finally {
            scenario.close()
        }
        val stopDeadline = SystemClock.uptimeMillis() + 10_000L
        while (NativeEngineBridge.sdlHostState != 4 && NativeEngineBridge.sdlHostState != 5 &&
            SystemClock.uptimeMillis() < stopDeadline) {
            SystemClock.sleep(50L)
        }
        assertEquals("SDL main loop did not stop cleanly", 4, NativeEngineBridge.sdlHostState)
    }

    @Test
    fun jvmBootstrapRemainsDisabledUntilUpstreamEngineIsIntegrated() {
        assertTrue(NativeEngineBridge.isLoaded)
        assertFalse(NativeEngineBridge.hasJvmBootstrap)
    }
}
