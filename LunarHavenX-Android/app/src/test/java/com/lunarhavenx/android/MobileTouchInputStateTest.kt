package com.lunarhavenx.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MobileTouchInputStateTest {
    @Test
    fun independentPointersKeepActionPressedUntilLastPointerReleases() {
        val state = MobileTouchInputState()

        assertTrue(state.press(10L, MobileTouchAction.MOVE_FORWARD))
        assertTrue(state.press(11L, MobileTouchAction.MOVE_FORWARD))
        assertTrue(state.isPressed(MobileTouchAction.MOVE_FORWARD))
        assertEquals(2, state.activePointerCount())

        state.release(10L)
        assertTrue(state.isPressed(MobileTouchAction.MOVE_FORWARD))
        assertEquals(1, state.activePointerCount())

        state.release(11L)
        assertFalse(state.isPressed(MobileTouchAction.MOVE_FORWARD))
        assertEquals(0, state.activePointerCount())
    }

    @Test
    fun releasingOnePointerDoesNotReleaseAnotherAction() {
        val state = MobileTouchInputState()

        state.press(20L, MobileTouchAction.MOVE_FORWARD)
        state.press(21L, MobileTouchAction.JUMP)
        state.release(20L)

        assertFalse(state.isPressed(MobileTouchAction.MOVE_FORWARD))
        assertTrue(state.isPressed(MobileTouchAction.JUMP))
    }

    @Test
    fun hidingHudClearsPointersAndRejectsNewPresses() {
        val state = MobileTouchInputState()
        state.press(30L, MobileTouchAction.ATTACK)

        state.setHudVisible(false)

        assertEquals(0, state.activePointerCount())
        assertFalse(state.isPressed(MobileTouchAction.ATTACK))
        assertFalse(state.press(31L, MobileTouchAction.USE))

        state.setHudVisible(true)
        assertTrue(state.press(32L, MobileTouchAction.USE))
    }

    @Test
    fun releaseAllClearsEveryActiveAction() {
        val state = MobileTouchInputState()
        state.press(40L, MobileTouchAction.MOVE_LEFT)
        state.press(41L, MobileTouchAction.SPRINT)
        state.press(42L, MobileTouchAction.USE)

        state.releaseAll()

        assertEquals(0, state.activePointerCount())
        assertTrue(state.pressedActions().isEmpty())
    }

    @Test
    fun releasingUnknownPointerIsSafe() {
        val state = MobileTouchInputState()
        state.press(50L, MobileTouchAction.JUMP)

        state.release(999L)

        assertTrue(state.isPressed(MobileTouchAction.JUMP))
        assertEquals(1, state.activePointerCount())
    }
}
