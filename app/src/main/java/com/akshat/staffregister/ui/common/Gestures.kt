package com.akshat.staffregister.ui.common

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/**
 * A clear sideways swipe triggers [onSwipeLeft] or [onSwipeRight]. Vertical scrolling and taps are
 * untouched because only horizontal drags that no child consumed are counted.
 */
@Composable
fun Modifier.horizontalSwipe(onSwipeLeft: (() -> Unit)? = null, onSwipeRight: (() -> Unit)? = null): Modifier {
    val left by rememberUpdatedState(onSwipeLeft)
    val right by rememberUpdatedState(onSwipeRight)
    return this.pointerInput(Unit) {
        val threshold = 72.dp.toPx()
        var total = 0f
        detectHorizontalDragGestures(
            onDragStart = { total = 0f },
            onDragCancel = { total = 0f },
            onDragEnd = {
                if (total <= -threshold) left?.invoke() else if (total >= threshold) right?.invoke()
            },
            onHorizontalDrag = { _, dragAmount -> total += dragAmount }
        )
    }
}
