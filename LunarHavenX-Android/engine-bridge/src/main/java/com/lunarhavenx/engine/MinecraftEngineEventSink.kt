package com.lunarhavenx.engine

import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface

/**
 * Narrow event contract between the Android game surface and a future
 * renderer/input adapter. Implementations must marshal work to the thread
 * required by their native engine and must not retain destroyed Surfaces.
 *
 * This interface intentionally has no SDL dependency: no SDL runtime or
 * Amethyst renderer is packaged in LunarHavenX yet.
 */
interface MinecraftEngineEventSink {
    fun onSurfaceCreated(surface: Surface, width: Int, height: Int) = Unit
    fun onSurfaceChanged(width: Int, height: Int) = Unit
    fun onSurfaceDestroyed() = Unit

    fun onTouchEvent(event: MotionEvent): Boolean = false
    fun onGenericMotionEvent(event: MotionEvent): Boolean = false
    fun onKeyEvent(event: KeyEvent): Boolean = false
}
