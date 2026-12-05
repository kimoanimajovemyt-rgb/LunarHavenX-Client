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

    /** Lifecycle notifications; implementations marshal them to SDL's owner thread. */
    fun hostResumed() = Unit
    fun hostPaused() = Unit
    fun hostStopped() = Unit
    fun hostDestroyed() = Unit
}

/**
 * Android lifecycle and input adapter. It only forwards input while the
 * Activity is resumed and a valid Surface exists; it does not initialize SDL.
 */
class Sdl3HostController(
    private val target: Sdl3EventTarget
) : MinecraftEngineEventSink {
    private val lifecycle = SdlHostLifecycleState()

    fun onHostResumed() {
        if (lifecycle.resumeHost()) target.hostResumed()
    }

    fun onHostPaused() {
        if (lifecycle.pauseHost()) target.hostPaused()
    }

    fun onHostStopped() {
        if (lifecycle.stopHost()) target.hostStopped()
    }

    fun onHostDestroyed() {
        if (lifecycle.destroyHost()) {
            if (lifecycle.endSurface()) target.surfaceDestroyed()
            target.hostDestroyed()
        }
    }

    override fun onSurfaceCreated(surface: Surface, width: Int, height: Int) {
        if (lifecycle.isHostDestroyed) return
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
        lifecycle.canForwardInput && target.touch(Sdl3InputTranslator.touch(event))

    override fun onGenericMotionEvent(event: MotionEvent): Boolean =
        lifecycle.canForwardInput && target.genericMotion(Sdl3InputTranslator.motion(event))

    override fun onKeyEvent(event: KeyEvent): Boolean =
        lifecycle.canForwardInput && target.key(Sdl3InputTranslator.key(event))
}

/** Pure state holder so Activity and Surface lifecycle rules can be tested without a device. */
internal class SdlHostLifecycleState {
    var hasSurface: Boolean = false
        private set
    var width: Int = 0
        private set
    var height: Int = 0
        private set
    var isHostResumed: Boolean = false
        private set
    var isHostStopped: Boolean = false
        private set
    var isHostDestroyed: Boolean = false
        private set

    val canForwardInput: Boolean
        get() = hasSurface && isHostResumed && !isHostStopped && !isHostDestroyed

    fun resumeHost(): Boolean {
        if (isHostDestroyed || isHostResumed) return false
        isHostResumed = true
        isHostStopped = false
        return true
    }

    fun pauseHost(): Boolean {
        if (isHostDestroyed || !isHostResumed) return false
        isHostResumed = false
        return true
    }

    fun stopHost(): Boolean {
        if (isHostDestroyed || isHostStopped) return false
        isHostResumed = false
        isHostStopped = true
        return true
    }

    fun destroyHost(): Boolean {
        if (isHostDestroyed) return false
        isHostResumed = false
        isHostStopped = true
        isHostDestroyed = true
        return true
    }

    fun beginSurface(): Boolean {
        if (isHostDestroyed) return false
        val replaced = hasSurface
        hasSurface = true
        width = 0
        height = 0
        return replaced
    }

    fun updateSize(newWidth: Int, newHeight: Int): Boolean {
        if (!hasSurface || isHostDestroyed || newWidth <= 0 || newHeight <= 0) return false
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
