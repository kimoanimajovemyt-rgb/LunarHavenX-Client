package com.lunarhavenx.engine

import android.view.KeyEvent
import android.view.MotionEvent
import android.view.Surface

/**
 * Backend boundary. Implementations translate these packets to SDL events on
 * SDL's required thread and must not retain a destroyed Android Surface.
 */
interface Sdl3EventTarget {
    fun surfaceCreated(surface: Surface, width: Int, height: Int)
    fun surfaceChanged(width: Int, height: Int)
    fun surfaceDestroyed()
    fun touch(frame: Sdl3TouchFrame): Boolean
    fun genericMotion(frame: Sdl3MotionFrame): Boolean
    fun key(stroke: Sdl3KeyStroke): Boolean
}

/** Android lifecycle and input adapter; it does not initialize SDL itself. */
class Sdl3HostController(
    private val target: Sdl3EventTarget
) : MinecraftEngineEventSink {
    private val lifecycle = SdlHostLifecycleState()

    override fun onSurfaceCreated(surface: Surface, width: Int, height: Int) {
        if (lifecycle.beginSurface()) target.surfaceDestroyed()
        target.surfaceCreated(surface, width, height)
    }

    override fun onSurfaceChanged(width: Int, height: Int) {
        if (lifecycle.updateSize(width, height)) target.surfaceChanged(width, height)
    }

    override fun onSurfaceDestroyed() {
        if (lifecycle.endSurface()) target.surfaceDestroyed()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean =
        lifecycle.hasSurface && target.touch(Sdl3InputTranslator.touch(event))

    override fun onGenericMotionEvent(event: MotionEvent): Boolean =
        lifecycle.hasSurface && target.genericMotion(Sdl3InputTranslator.motion(event))

    override fun onKeyEvent(event: KeyEvent): Boolean =
        lifecycle.hasSurface && target.key(Sdl3InputTranslator.key(event))
}

/** Pure state holder so lifecycle rules can be tested without an Android device. */
internal class SdlHostLifecycleState {
    var hasSurface: Boolean = false
        private set
    var width: Int = 0
        private set
    var height: Int = 0
        private set

    fun beginSurface(): Boolean {
        val replaced = hasSurface
        hasSurface = true
        width = 0
        height = 0
        return replaced
    }

    fun updateSize(newWidth: Int, newHeight: Int): Boolean {
        if (!hasSurface || newWidth <= 0 || newHeight <= 0) return false
        if (width == newWidth && height == newHeight) return false
        width = newWidth
        height = newHeight
        return true
    }

    fun endSurface(): Boolean {
        val detached = hasSurface
        hasSurface = false
        width = 0
        height = 0
        return detached
    }
}
