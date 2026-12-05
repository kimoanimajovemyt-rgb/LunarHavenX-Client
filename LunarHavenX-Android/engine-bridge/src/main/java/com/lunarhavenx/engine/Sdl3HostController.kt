package com.lunarhavenx.engine

import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface

/**
 * Narrow adapter between MinecraftGameSurfaceView and a future SDL3 backend.
 *
 * This class deliberately does not load or initialize SDL. The injected target
 * must be the audited SDL/LWJGL implementation; until then no target is installed
 * and the game remains unavailable.
 */
interface Sdl3EventTarget {
    fun surfaceCreated(surface: Surface, width: Int, height: Int)
    fun surfaceChanged(width: Int, height: Int)
    fun surfaceDestroyed()
    fun touch(event: MotionEvent): Boolean
    fun genericMotion(event: MotionEvent): Boolean
    fun key(event: KeyEvent): Boolean
}

/**
 * Tracks Surface ownership and prevents input from reaching a renderer after
 * Android has destroyed its Surface. Target implementations must marshal calls
 * to the thread required by SDL and must not retain a destroyed Surface.
 */
class Sdl3HostController(
    private val target: Sdl3EventTarget
) : MinecraftEngineEventSink {
    private val lifecycle = SdlHostLifecycleState()

    override fun onSurfaceCreated(surface: Surface, width: Int, height: Int) {
        if (lifecycle.beginSurface()) {
            target.surfaceDestroyed()
        }
        target.surfaceCreated(surface, width, height)
    }

    override fun onSurfaceChanged(width: Int, height: Int) {
        if (lifecycle.updateSize(width, height)) {
            target.surfaceChanged(width, height)
        }
    }

    override fun onSurfaceDestroyed() {
        if (lifecycle.endSurface()) {
            target.surfaceDestroyed()
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean =
        lifecycle.hasSurface && target.touch(event)

    override fun onGenericMotionEvent(event: MotionEvent): Boolean =
        lifecycle.hasSurface && target.genericMotion(event)

    override fun onKeyEvent(event: KeyEvent): Boolean =
        lifecycle.hasSurface && target.key(event)
}

/** Pure state holder so lifecycle rules can be tested without an Android device. */
internal class SdlHostLifecycleState {
    var hasSurface: Boolean = false
        private set

    var width: Int = 0
        private set

    var height: Int = 0
        private set

    /** Returns true when a previous Surface was still attached. */
    fun beginSurface(): Boolean {
        val replaced = hasSurface
        hasSurface = true
        width = 0
        height = 0
        return replaced
    }

    /** Returns true only for a valid size update while a Surface is attached. */
    fun updateSize(newWidth: Int, newHeight: Int): Boolean {
        if (!hasSurface || newWidth <= 0 || newHeight <= 0) return false
        if (width == newWidth && height == newHeight) return false
        width = newWidth
        height = newHeight
        return true
    }

    /** Returns true when there was a Surface to release. */
    fun endSurface(): Boolean {
        val detached = hasSurface
        hasSurface = false
        width = 0
        height = 0
        return detached
    }
}
