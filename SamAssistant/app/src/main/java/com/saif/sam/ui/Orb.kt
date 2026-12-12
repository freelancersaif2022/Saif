package com.saif.sam.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.saif.sam.core.AssistantStatus
import com.saif.sam.core.Mood
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** SAM's living "face": a glowing orb that breathes, reacts to your voice and changes colour with mood. */
@Composable
fun SamOrb(status: AssistantStatus, mood: Mood, rms: Float, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "orb")
    val sleeping = status == AssistantStatus.SLEEPING || status == AssistantStatus.OFF
    val breath by inf.animateFloat(
        0f, 1f, infiniteRepeatable(tween(if (sleeping) 3200 else 1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath"
    )
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(if (status == AssistantStatus.THINKING) 1100 else 9000, easing = LinearEasing)), label = "spin")
    val wave by inf.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "wave")

    val level by animateFloatAsState(
        targetValue = when (status) {
            AssistantStatus.LISTENING -> 0.25f + rms * 0.75f
            AssistantStatus.SPEAKING -> 0.55f + breath * 0.35f
            AssistantStatus.THINKING, AssistantStatus.WORKING -> 0.4f
            AssistantStatus.WAKING -> 0.8f
            else -> 0.08f
        },
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 260f), label = "level"
    )
    val primary by animateColorAsState(if (status == AssistantStatus.OFF) Color(0xFF3A3D5C) else mood.primary, tween(700), label = "p")
    val secondary by animateColorAsState(if (status == AssistantStatus.OFF) Color(0xFF26283F) else mood.secondary, tween(700), label = "s")
    val alpha = if (sleeping) 0.55f + breath * 0.2f else 1f

    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height / 2)
        val base = size.minDimension * 0.22f
        val r = base * (1f + level * 0.28f + breath * 0.04f)

        // Outer glow
        drawCircle(
            Brush.radialGradient(listOf(primary.copy(alpha = 0.35f * alpha), Color.Transparent), c, r * 2.6f),
            radius = r * 2.6f, center = c
        )
        // Ripples
        for (i in 0..2) {
            val p = ((breath + i / 3f) % 1f)
            drawCircle(
                primary.copy(alpha = (1f - p) * 0.25f * alpha * (0.4f + level)),
                radius = r * (1.15f + p * 0.9f), center = c, style = Stroke(width = 2f)
            )
        }
        // Rotating arcs
        rotate(spin, c) {
            drawArc(
                Brush.sweepGradient(listOf(Color.Transparent, secondary.copy(alpha = 0.9f * alpha), Color.Transparent), c),
                startAngle = 0f, sweepAngle = 140f, useCenter = false,
                topLeft = Offset(c.x - r * 1.32f, c.y - r * 1.32f),
                size = androidx.compose.ui.geometry.Size(r * 2.64f, r * 2.64f),
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )
        }
        rotate(-spin * 0.7f, c) {
            drawArc(
                primary.copy(alpha = 0.6f * alpha),
                startAngle = 200f, sweepAngle = 70f, useCenter = false,
                topLeft = Offset(c.x - r * 1.5f, c.y - r * 1.5f),
                size = androidx.compose.ui.geometry.Size(r * 3f, r * 3f),
                style = Stroke(width = 3f, cap = StrokeCap.Round)
            )
        }
        // Core
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.95f * alpha), secondary.copy(alpha = alpha), primary.copy(alpha = alpha), primary.copy(alpha = 0.2f)), Offset(c.x - r * 0.25f, c.y - r * 0.3f), r * 1.25f),
            radius = r, center = c
        )
        // Voice wave across the core
        if (!sleeping) {
            val path = Path()
            val steps = 60
            for (s in 0..steps) {
                val x = c.x - r * 0.8f + (r * 1.6f) * s / steps
                val nx = (s.toFloat() / steps) * 2f - 1f
                val env = (1f - nx * nx)
                val y = c.y + sin(nx * 9f + wave * 2f) * r * 0.22f * level * env + cos(nx * 4f - wave) * r * 0.06f * env
                if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, Color.White.copy(alpha = 0.85f), style = Stroke(width = 4f, cap = StrokeCap.Round))
        }
    }
}
