package com.namazalarm.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.namazalarm.ui.theme.Gold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Subtle Islamic geometric (8-point star) pattern drawn behind the next-prayer card. */
@Composable
fun GeometricPattern(modifier: Modifier = Modifier, color: Color = Gold.copy(alpha = 0.10f)) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = minOf(size.width, size.height) * 0.42f
        for (k in 0 until 8) {
            val a = k * PI / 4
            drawLine(
                color, Offset(cx, cy),
                Offset((cx + r * cos(a)).toFloat(), (cy + r * sin(a)).toFloat()),
                strokeWidth = 2f
            )
        }
        drawCircle(color, radius = r * 0.55f, style = Stroke(width = 2f))
        drawCircle(color, radius = r, style = Stroke(width = 2f))
    }
}

/** Animated equalizer bars shown while a sound preview is playing. */
@Composable
fun EqualizerBars(playing: Boolean, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "eq")
    val heights = (0 until 5).map { i ->
        transition.animateFloat(
            initialValue = 0.2f, targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(420 + i * 90, easing = LinearEasing), RepeatMode.Reverse
            ), label = "bar$i"
        )
    }
    Box(modifier.size(width = 56.dp, height = 28.dp)) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val barW = size.width / 5
            heights.forEachIndexed { i, h ->
                val frac = if (playing) h.value else 0.2f
                drawRect(
                    color = Gold,
                    topLeft = Offset(i * barW + 2, size.height * (1 - frac)),
                    size = androidx.compose.ui.geometry.Size(barW - 4, size.height * frac)
                )
            }
        }
    }
}

fun formatTime(hour: Int, minute: Int, use24h: Boolean): String {
    return if (use24h) "%02d:%02d".format(hour, minute)
    else {
        val h12 = when (hour % 12) { 0 -> 12; else -> hour % 12 }
        val ampm = if (hour < 12) "AM" else "PM"
        "%02d:%02d %s".format(h12, minute, ampm)
    }
}

fun formatCountdown(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return "%02d:%02d:%02d".format(h, m, sec)
}

val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
