package com.akshat.staffregister.ui.common

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * A dialog that grows out of [origin] (a point in window pixels, normally the button that opened
 * it) while fading in. With no origin it grows from its own centre.
 */
@Composable
fun GrowInDialog(origin: Offset?, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }
        val progress by animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = tween(300, easing = FastOutSlowInEasing),
            label = "grow"
        )
        var bounds by remember { mutableStateOf<Rect?>(null) }
        Box(
            Modifier
                .padding(horizontal = 24.dp)
                .onGloballyPositioned { bounds = it.boundsInWindow() }
                .graphicsLayer {
                    val s = 0.3f + 0.7f * progress
                    scaleX = s
                    scaleY = s
                    alpha = progress
                    val b = bounds
                    transformOrigin = if (b != null && origin != null && b.width > 0f && b.height > 0f) {
                        TransformOrigin((origin.x - b.left) / b.width, (origin.y - b.top) / b.height)
                    } else {
                        TransformOrigin.Center
                    }
                }
        ) {
            content()
        }
    }
}
