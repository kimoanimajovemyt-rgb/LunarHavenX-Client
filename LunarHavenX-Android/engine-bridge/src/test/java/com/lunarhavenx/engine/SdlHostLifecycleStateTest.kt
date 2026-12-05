package com.lunarhavenx.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SdlHostLifecycleStateTest {
    @Test
    fun inputIsBlockedUntilSurfaceIsCreatedAndHostResumed() {
        val state = SdlHostLifecycleState()

        assertFalse(state.hasSurface)
        assertFalse(state.canForwardInput)
        assertFalse(state.updateSize(1280, 720))
        assertEquals(0, state.width)
        assertEquals(0, state.height)

        state.beginSurface()
        assertFalse(state.canForwardInput)
        state.resumeHost()
        assertTrue(state.canForwardInput)
    }

    @Test
    fun acceptsOnlyPositiveSurfaceSizesAndIgnoresDuplicateSizes() {
        val state = SdlHostLifecycleState()
        state.beginSurface()

        assertFalse(state.updateSize(0, 720))
        assertFalse(state.updateSize(1280, 0))
        assertTrue(state.updateSize(1280, 720))
        assertFalse(state.updateSize(1280, 720))
        assertEquals(1280, state.width)
        assertEquals(720, state.height)
    }

    @Test
    fun replacingSurfaceReportsPreviousSurfaceAndResetsSize() {
        val state = SdlHostLifecycleState()
        assertFalse(state.beginSurface())
        assertTrue(state.updateSize(1920, 1080))

        assertTrue(state.beginSurface())
        assertTrue(state.hasSurface)
        assertEquals(0, state.width)
        assertEquals(0, state.height)
    }

    @Test
    fun destroyingSurfaceIsIdempotentAndClearsDimensions() {
        val state = SdlHostLifecycleState()
        state.beginSurface()
        state.updateSize(800, 600)

        assertTrue(state.endSurface())
        assertFalse(state.endSurface())
        assertFalse(state.hasSurface)
        assertEquals(0, state.width)
        assertEquals(0, state.height)
    }

    @Test
    fun pauseAndStopBlockInputUntilTheHostResumes() {
        val state = SdlHostLifecycleState()
        state.beginSurface()
        state.resumeHost()
        assertTrue(state.canForwardInput)

        assertTrue(state.pauseHost())
        assertFalse(state.canForwardInput)
        assertFalse(state.pauseHost())

        assertTrue(state.resumeHost())
        assertTrue(state.canForwardInput)
        assertTrue(state.stopHost())
        assertFalse(state.canForwardInput)
        assertFalse(state.stopHost())
        assertTrue(state.resumeHost())
        assertTrue(state.canForwardInput)
    }

    @Test
    fun destroyedHostCannotResumeOrAcceptNewSurface() {
        val state = SdlHostLifecycleState()
        state.beginSurface()
        state.resumeHost()

        assertTrue(state.destroyHost())
        assertFalse(state.destroyHost())
        assertFalse(state.canForwardInput)
        assertFalse(state.resumeHost())
        assertFalse(state.beginSurface())
        assertFalse(state.updateSize(800, 600))
    }
}
