package com.lunarhavenx.engine

import android.view.KeyEvent
import android.view.MotionEvent

/** Platform-neutral input packets. A concrete SDL backend maps these to SDL events. */
enum class Sdl3TouchAction { DOWN, UP, POINTER_DOWN, POINTER_UP, MOVE, CANCEL, OTHER }
enum class Sdl3KeyAction { DOWN, UP, MULTIPLE, OTHER }
enum class Sdl3MouseAction { MOVE, HOVER_MOVE, BUTTON_PRESS, BUTTON_RELEASE, SCROLL, OTHER }

data class Sdl3TouchPoint(
    val pointerId: Int,
    val x: Float,
    val y: Float,
    val pressure: Float,
    val size: Float,
    val toolType: Int
)

data class Sdl3TouchFrame(
    val action: Sdl3TouchAction,
    val actionPointerId: Int,
    val eventTimeMillis: Long,
    val pointers: List<Sdl3TouchPoint>
)

data class Sdl3KeyStroke(
    val action: Sdl3KeyAction,
    val keyCode: Int,
    val scanCode: Int,
    val repeatCount: Int,
    val metaState: Int,
    val unicodeCodePoint: Int,
    val deviceId: Int,
    val eventTimeMillis: Long
)

sealed class Sdl3MotionFrame {
    data class Mouse(
        val action: Sdl3MouseAction,
        val x: Float,
        val y: Float,
        val relativeX: Float,
        val relativeY: Float,
        val horizontalScroll: Float,
        val verticalScroll: Float,
        val buttonState: Int,
        val metaState: Int,
        val source: Int,
        val deviceId: Int,
        val eventTimeMillis: Long
    ) : Sdl3MotionFrame()

    data class Gamepad(
        val deviceId: Int,
        val source: Int,
        val eventTimeMillis: Long,
        val axes: Map<Int, Float>
    ) : Sdl3MotionFrame()
}

/** Converts Android events without depending on SDL Java classes or native headers. */
object Sdl3InputTranslator {
    private val gamepadAxes = intArrayOf(
        MotionEvent.AXIS_X,
        MotionEvent.AXIS_Y,
        MotionEvent.AXIS_Z,
        MotionEvent.AXIS_RX,
        MotionEvent.AXIS_RY,
        MotionEvent.AXIS_RZ,
        MotionEvent.AXIS_HAT_X,
        MotionEvent.AXIS_HAT_Y,
        MotionEvent.AXIS_LTRIGGER,
        MotionEvent.AXIS_RTRIGGER,
        MotionEvent.AXIS_BRAKE,
        MotionEvent.AXIS_GAS
    )

    fun touch(event: MotionEvent): Sdl3TouchFrame {
        val points = ArrayList<Sdl3TouchPoint>(event.pointerCount)
        for (index in 0 until event.pointerCount) {
            points += Sdl3TouchPoint(
                pointerId = event.getPointerId(index),
                x = event.getX(index),
                y = event.getY(index),
                pressure = event.getPressure(index),
                size = event.getSize(index),
                toolType = event.getToolType(index)
            )
        }
        val actionIndex = event.actionIndex.coerceIn(0, (event.pointerCount - 1).coerceAtLeast(0))
        val actionPointerId = if (event.pointerCount > 0) event.getPointerId(actionIndex) else -1
        return Sdl3TouchFrame(
            action = mapTouchAction(event.actionMasked),
            actionPointerId = actionPointerId,
            eventTimeMillis = event.eventTime,
            pointers = points
        )
    }

    fun key(event: KeyEvent): Sdl3KeyStroke = Sdl3KeyStroke(
        action = mapKeyAction(event.action),
        keyCode = event.keyCode,
        scanCode = event.scanCode,
        repeatCount = event.repeatCount,
        metaState = event.metaState,
        unicodeCodePoint = event.unicodeChar,
        deviceId = event.deviceId,
        eventTimeMillis = event.eventTime
    )

    fun motion(event: MotionEvent): Sdl3MotionFrame {
        val isGamepad = event.isFromSource(android.view.InputDevice.SOURCE_JOYSTICK) ||
            event.isFromSource(android.view.InputDevice.SOURCE_GAMEPAD) ||
            event.isFromSource(android.view.InputDevice.SOURCE_DPAD)

        if (isGamepad) {
            val axes = LinkedHashMap<Int, Float>()
            for (axis in gamepadAxes) {
                val value = event.getAxisValue(axis)
                if (value != 0f) axes[axis] = value
            }
            return Sdl3MotionFrame.Gamepad(
                deviceId = event.deviceId,
                source = event.source,
                eventTimeMillis = event.eventTime,
                axes = axes
            )
        }

        return Sdl3MotionFrame.Mouse(
            action = mapMouseAction(event.actionMasked),
            x = event.x,
            y = event.y,
            relativeX = event.getAxisValue(MotionEvent.AXIS_RELATIVE_X),
            relativeY = event.getAxisValue(MotionEvent.AXIS_RELATIVE_Y),
            horizontalScroll = event.getAxisValue(MotionEvent.AXIS_HSCROLL),
            verticalScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL),
            buttonState = event.buttonState,
            metaState = event.metaState,
            source = event.source,
            deviceId = event.deviceId,
            eventTimeMillis = event.eventTime
        )
    }

    internal fun mapTouchAction(action: Int): Sdl3TouchAction = when (action) {
        MotionEvent.ACTION_DOWN -> Sdl3TouchAction.DOWN
        MotionEvent.ACTION_UP -> Sdl3TouchAction.UP
        MotionEvent.ACTION_POINTER_DOWN -> Sdl3TouchAction.POINTER_DOWN
        MotionEvent.ACTION_POINTER_UP -> Sdl3TouchAction.POINTER_UP
        MotionEvent.ACTION_MOVE -> Sdl3TouchAction.MOVE
        MotionEvent.ACTION_CANCEL -> Sdl3TouchAction.CANCEL
        else -> Sdl3TouchAction.OTHER
    }

    internal fun mapKeyAction(action: Int): Sdl3KeyAction = when (action) {
        KeyEvent.ACTION_DOWN -> Sdl3KeyAction.DOWN
        KeyEvent.ACTION_UP -> Sdl3KeyAction.UP
        KeyEvent.ACTION_MULTIPLE -> Sdl3KeyAction.MULTIPLE
        else -> Sdl3KeyAction.OTHER
    }

    internal fun mapMouseAction(action: Int): Sdl3MouseAction = when (action) {
        MotionEvent.ACTION_MOVE -> Sdl3MouseAction.MOVE
        MotionEvent.ACTION_HOVER_MOVE -> Sdl3MouseAction.HOVER_MOVE
        MotionEvent.ACTION_BUTTON_PRESS -> Sdl3MouseAction.BUTTON_PRESS
        MotionEvent.ACTION_BUTTON_RELEASE -> Sdl3MouseAction.BUTTON_RELEASE
        MotionEvent.ACTION_SCROLL -> Sdl3MouseAction.SCROLL
        else -> Sdl3MouseAction.OTHER
    }
}
