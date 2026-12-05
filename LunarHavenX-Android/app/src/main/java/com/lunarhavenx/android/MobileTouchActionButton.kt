package com.lunarhavenx.android

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Reusable hold-to-press touch control for the future Java input overlay.
 *
 * This component only reports ordinary player actions. The supplied callback
 * must forward them through the Java game's normal input/key-mapping layer;
 * it must never change combat attributes, timing, reach, hitboxes or packets.
 */
@Composable
fun MobileTouchActionButton(
    label: String,
    action: MobileTouchAction,
    inputState: MobileTouchInputState,
    enabled: Boolean,
    size: Dp = 56.dp,
    opacity: Float = 0.82f,
    onActionChanged: (MobileTouchAction, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeOpacity = opacity.coerceIn(0.25f, 1f)
    Box(
        modifier = modifier
            .size(size)
            .background(
                color = Color(0xFF087BFF).copy(alpha = safeOpacity * 0.78f),
                shape = RoundedCornerShape(12.dp)
            )
            .pointerInput(inputState, action, enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val pointerId = down.id.value
                    val accepted = inputState.press(pointerId, action)
                    if (accepted) onActionChanged(action, true)
                    try {
                        waitForUpOrCancellation()
                    } finally {
                        inputState.release(pointerId)
                        if (accepted) onActionChanged(action, false)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
