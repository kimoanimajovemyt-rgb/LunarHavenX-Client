package com.lunarhavenx.engine

import android.view.KeyEvent
import android.view.MotionEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class Sdl3InputTranslatorTest {
    @Test
    fun mapsAllTouchLifecycleActions() {
        assertEquals(Sdl3TouchAction.DOWN, Sdl3InputTranslator.mapTouchAction(MotionEvent.ACTION_DOWN))
        assertEquals(Sdl3TouchAction.UP, Sdl3InputTranslator.mapTouchAction(MotionEvent.ACTION_UP))
        assertEquals(Sdl3TouchAction.POINTER_DOWN, Sdl3InputTranslator.mapTouchAction(MotionEvent.ACTION_POINTER_DOWN))
        assertEquals(Sdl3TouchAction.POINTER_UP, Sdl3InputTranslator.mapTouchAction(MotionEvent.ACTION_POINTER_UP))
        assertEquals(Sdl3TouchAction.MOVE, Sdl3InputTranslator.mapTouchAction(MotionEvent.ACTION_MOVE))
        assertEquals(Sdl3TouchAction.CANCEL, Sdl3InputTranslator.mapTouchAction(MotionEvent.ACTION_CANCEL))
        assertEquals(Sdl3TouchAction.OTHER, Sdl3InputTranslator.mapTouchAction(-1))
    }

    @Test
    fun mapsKeyDownUpAndMultiple() {
        assertEquals(Sdl3KeyAction.DOWN, Sdl3InputTranslator.mapKeyAction(KeyEvent.ACTION_DOWN))
        assertEquals(Sdl3KeyAction.UP, Sdl3InputTranslator.mapKeyAction(KeyEvent.ACTION_UP))
        assertEquals(Sdl3KeyAction.MULTIPLE, Sdl3InputTranslator.mapKeyAction(KeyEvent.ACTION_MULTIPLE))
        assertEquals(Sdl3KeyAction.OTHER, Sdl3InputTranslator.mapKeyAction(-1))
    }

    @Test
    fun mapsMouseMotionAndScrollActions() {
        assertEquals(Sdl3MouseAction.MOVE, Sdl3InputTranslator.mapMouseAction(MotionEvent.ACTION_MOVE))
        assertEquals(Sdl3MouseAction.HOVER_MOVE, Sdl3InputTranslator.mapMouseAction(MotionEvent.ACTION_HOVER_MOVE))
        assertEquals(Sdl3MouseAction.BUTTON_PRESS, Sdl3InputTranslator.mapMouseAction(MotionEvent.ACTION_BUTTON_PRESS))
        assertEquals(Sdl3MouseAction.BUTTON_RELEASE, Sdl3InputTranslator.mapMouseAction(MotionEvent.ACTION_BUTTON_RELEASE))
        assertEquals(Sdl3MouseAction.SCROLL, Sdl3InputTranslator.mapMouseAction(MotionEvent.ACTION_SCROLL))
        assertEquals(Sdl3MouseAction.OTHER, Sdl3InputTranslator.mapMouseAction(-1))
    }
}
