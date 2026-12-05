package com.lunarhavenx.android

/**
 * Tracks virtual touch-button presses independently from the Minecraft engine.
 *
 * The state is deliberately small and deterministic so the future Android
 * input adapter can forward press/release transitions to the Java runtime.
 * Every pointer must be released on UP/CANCEL; hiding the HUD clears all
 * active pointers to prevent a stuck movement/action input.
 */
enum class MobileTouchAction {
    MOVE_FORWARD,
    MOVE_BACK,
    MOVE_LEFT,
    MOVE_RIGHT,
    JUMP,
    SNEAK,
    SPRINT,
    ATTACK,
    USE,
    DROP_ITEM
}

class MobileTouchInputState {
    private val pointerActions = LinkedHashMap<Long, MobileTouchAction>()
    private var hudVisible: Boolean = true

    @Synchronized
    fun press(pointerId: Long, action: MobileTouchAction): Boolean {
        if (!hudVisible) return false
        pointerActions[pointerId] = action
        return true
    }

    /** Releases only the pointer that received UP or CANCEL. */
    @Synchronized
    fun release(pointerId: Long) {
        pointerActions.remove(pointerId)
    }

    /** Called whenever the touch HUD is hidden, paused, or detached. */
    @Synchronized
    fun setHudVisible(visible: Boolean) {
        hudVisible = visible
        if (!visible) pointerActions.clear()
    }

    /** Safety fallback for focus loss, activity pause, or input cancellation. */
    @Synchronized
    fun releaseAll() {
        pointerActions.clear()
    }

    @Synchronized
    fun isPressed(action: MobileTouchAction): Boolean =
        pointerActions.values.any { it == action }

    @Synchronized
    fun pressedActions(): Set<MobileTouchAction> =
        pointerActions.values.toSet()

    @Synchronized
    fun activePointerCount(): Int = pointerActions.size

    @Synchronized
    fun isHudVisible(): Boolean = hudVisible
}
