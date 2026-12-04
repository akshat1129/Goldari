package com.akshat.staffregister.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akshat.staffregister.domain.SplashMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * The first-open-of-the-day entrance: dark mode flies through stars, light mode flies through a
 * pale morning sky, and the greeting fades in at the centre. Tap anywhere to skip. A SHORT mode
 * is only a brief greeting fade for quick re-opens.
 */
@Composable
fun EntranceSplash(
    dark: Boolean,
    mode: SplashMode,
    title: String,
    subtitle: String,
    onFinished: () -> Unit
) {
    val progress = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    var finishing by remember { mutableStateOf(false) }

    fun finish() {
        if (finishing) return
        finishing = true
        scope.launch {
            fade.animateTo(0f, tween(250))
            onFinished()
        }
    }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(if (mode == SplashMode.FULL) 2500 else 520, easing = LinearEasing))
        if (mode == SplashMode.FULL) delay(250)
        finish()
    }

    val p = progress.value
    val full = mode == SplashMode.FULL
    val mainColor = if (!full) MaterialTheme.colorScheme.onBackground else if (dark) Color.White else Color(0xFF0B4F4A)
    val mainAlpha = if (full) ((p - 0.35f) / 0.3f).coerceIn(0f, 1f) else when {
        p < 0.25f -> p / 0.25f
        p > 0.75f -> (1f - p) / 0.25f
        else -> 1f
    }
    val subAlpha = if (full) ((p - 0.62f) / 0.25f).coerceIn(0f, 1f) else 0f

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish() },
        contentAlignment = Alignment.Center
    ) {
        if (full) {
            WarpBackground(p, dark, Modifier.fillMaxSize())
        } else {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Text(
                title,
                color = mainColor,
                fontSize = 30.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha = mainAlpha
                    val s = 0.95f + 0.05f * mainAlpha
                    scaleX = s
                    scaleY = s
                }
            )
            if (full && subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    color = mainColor.copy(alpha = 0.8f),
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp).graphicsLayer { alpha = subAlpha }
                )
            }
        }
    }
}

private class Streak(val angle: Float, val phase: Float, val weight: Float)

private const val TWO_PI = (2.0 * PI).toFloat()

@Composable
private fun WarpBackground(progress: Float, dark: Boolean, modifier: Modifier) {
    val stars = remember {
        val r = Random(7)
        List(150) { Streak(r.nextFloat() * TWO_PI, r.nextFloat(), 0.45f + r.nextFloat() * 0.55f) }
    }
    val clouds = remember {
        val r = Random(11)
        List(7) { Streak(r.nextFloat() * TWO_PI, r.nextFloat(), 0.5f + r.nextFloat() * 0.5f) }
    }
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val center = Offset(cx, cy)
        val maxR = hypot(cx, cy)

        if (dark) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF040A12), Color(0xFF0B1816))))
        } else {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFD6F0EC), Color(0xFFF7FBFA))))
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0x99FFFFFF), Color.Transparent), center = center, radius = maxR * 0.7f),
                radius = maxR * 0.7f,
                center = center
            )
        }

        // Fast at the start, easing to a stop as the greeting appears.
        val t = progress.coerceIn(0f, 1f)
        val dist = 7f * (1f - (1f - t) * (1f - t) * (1f - t))
        val streak = 0.16f * (1f - t) * (1f - t) + 0.004f
        val lineColor = if (dark) Color.White else Color(0xFF0F766E)

        stars.forEach { s ->
            val u = (s.phase + dist) % 1f
            val head = maxR * u * u
            val tailU = (u - streak * (0.4f + 0.6f * u)).coerceAtLeast(0f)
            val tail = maxR * tailU * tailU
            val dx = cos(s.angle)
            val dy = sin(s.angle)
            val alpha = (u * 1.4f).coerceAtMost(1f) * s.weight * (if (dark) 1f else 0.45f)
            drawLine(
                color = lineColor.copy(alpha = alpha),
                start = Offset(cx + dx * tail, cy + dy * tail),
                end = Offset(cx + dx * head, cy + dy * head),
                strokeWidth = (1f + 2.2f * u) * density,
                cap = StrokeCap.Round
            )
        }

        if (!dark) {
            // Soft clouds drifting past on the way through the morning sky.
            clouds.forEach { c ->
                val u = (c.phase + dist * 0.35f) % 1f
                val r = maxR * (0.15f + 0.85f * u * u)
                val pos = Offset(cx + cos(c.angle) * r, cy + sin(c.angle) * r)
                val puff = maxR * (0.12f + 0.5f * u)
                val a = sin(PI.toFloat() * u) * 0.75f * c.weight
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color.White.copy(alpha = a), Color.Transparent), center = pos, radius = puff),
                    radius = puff,
                    center = pos
                )
            }
        }
    }
}
