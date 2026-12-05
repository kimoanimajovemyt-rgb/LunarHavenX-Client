package com.lunarhavenx.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SdlHostLifecycleStateTest {
    @Test
    fun inputIsBlockedUntilSurfaceIsCreated() {
        val state = SdlHostLifecycleState()

        assertFalse(state.hasSurface)
        assertFalse(state.updateSize(1280, 720))
        assertEquals(0, state.width)
        assertEquals(0, state.height)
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
}
