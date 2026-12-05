package com.lunarhavenx.engine

import android.content.Context
import android.util.AttributeSet
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView

/**
 * Android-owned game surface for the future Amethyst/LWJGL renderer.
 *
 * This view owns Android Surface lifecycle and retains no Activity reference.
 * Engine events are exposed through [MinecraftEngineEventSink], keeping the
 * Android view independent from SDL and Amethyst implementation classes.
 */
class MinecraftGameSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SurfaceView(context, attrs), SurfaceHolder.Callback {

    interface InputListener {
        fun onTouchEvent(event: MotionEvent): Boolean = false
        fun onGenericMotionEvent(event: MotionEvent): Boolean = false
        fun onKeyEvent(event: KeyEvent): Boolean = false
        fun onSurfaceChanged(width: Int, height: Int) = Unit
        fun onSurfaceAvailabilityChanged(available: Boolean, reason: String?) = Unit
    }

    var inputListener: InputListener? = null

    /**
     * Optional engine adapter. A concrete SDL adapter must only be installed
     * after the matching SDL Java glue and native runtime have been audited
     * and packaged. Setting this property alone does not initialize SDL.
     */
    var engineEventSink: MinecraftEngineEventSink? = null

    var isNativeSurfaceAttached: Boolean = false
        private set

    init {
        holder.addCallback(this)
        isFocusable = true
        isFocusableInTouchMode = true
        isClickable = true
        keepScreenOn = true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        isNativeSurfaceAttached = NativeEngineBridge.attachSurface(holder.surface)
        engineEventSink?.onSurfaceCreated(holder.surface, width, height)
        inputListener?.onSurfaceAvailabilityChanged(
            isNativeSurfaceAttached,
            if (isNativeSurfaceAttached) null else "A ponte JNI não conseguiu adquirir a Surface Android."
        )
    }

    override fun surfaceChanged(
        holder: SurfaceHolder,
        format: Int,
        width: Int,
        height: Int
    ) {
        engineEventSink?.onSurfaceChanged(width, height)
        inputListener?.onSurfaceChanged(width, height)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        engineEventSink?.onSurfaceDestroyed()
        NativeEngineBridge.detachSurface()
        isNativeSurfaceAttached = false
        inputListener?.onSurfaceAvailabilityChanged(false, "A Surface Android foi destruída.")
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (engineEventSink?.onTouchEvent(event) == true) return true
        val handled = inputListener?.onTouchEvent(event) ?: false
        return handled || super.onTouchEvent(event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        val isController = event.isFromSource(InputDevice.SOURCE_JOYSTICK) ||
            event.isFromSource(InputDevice.SOURCE_GAMEPAD) ||
            event.isFromSource(InputDevice.SOURCE_DPAD)
        val isMouse = event.isFromSource(InputDevice.SOURCE_MOUSE)
        if (!isController && !isMouse) return super.onGenericMotionEvent(event)
        if (engineEventSink?.onGenericMotionEvent(event) == true) return true
        return (inputListener?.onGenericMotionEvent(event) == true) ||
            super.onGenericMotionEvent(event)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        return (engineEventSink?.onKeyEvent(event) == true) ||
            (inputListener?.onKeyEvent(event) == true) ||
            super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        return (engineEventSink?.onKeyEvent(event) == true) ||
            (inputListener?.onKeyEvent(event) == true) ||
            super.onKeyUp(keyCode, event)
    }
}
