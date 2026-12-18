package com.nimbusforge.stratodive.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nimbusforge.stratodive.audio.Sfx
import com.nimbusforge.stratodive.game.Levels
import com.nimbusforge.stratodive.game.Painter
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** When set, animated screens freeze at this time (used for store screenshots). */
val LocalFixedTime = androidx.compose.runtime.staticCompositionLocalOf<Float?> { null }

@Composable
fun rememberClock(): State<Float> {
    val fixed = LocalFixedTime.current
    val t = remember { mutableFloatStateOf(fixed ?: 0f) }
    if (fixed != null) return t
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { n -> t.floatValue = (n - start) / 1_000_000_000f }
    }
    return t
}

private fun ease(x: Float) = (1f - (1f - x.coerceIn(0f, 1f)).let { it * it * it })
private fun seg(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)

/** Cinematic trailer-style intro drawn entirely in code (no images, no loading bar). */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val clock = rememberClock()
    val painter = remember { Painter() }
    val sound = LocalSound.current
    val level = remember { Levels.all[9] }
    val done = remember { booleanArrayOf(false, false, false) }

    LaunchedEffect(Unit) {
        sound?.startMusic()
        while (true) {
            val t = withFrameNanos { clock.value }
            if (t > 2.3f && !done[0]) { done[0] = true; sound?.play(Sfx.RING, 0.8f) }
            if (t > 3.15f && !done[1]) { done[1] = true; sound?.play(Sfx.CHUTE, 0.9f) }
            if (t > 5.4f && !done[2]) { done[2] = true; onDone(); break }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .clickable(remember { MutableInteractionSource() }, null) { if (!done[2]) { done[2] = true; onDone() } }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val t = clock.value
            val w = size.width; val h = size.height
            drawRect(Brush.verticalGradient(listOf(Color(0xFF02030A), Color(0xFF0A1238), Color(0xFF1B1452))))
            // hyperspace warp stars
            val warpA = 1f - seg(t, 1.4f, 2.2f)
            if (warpA > 0f) {
                val c = Offset(w / 2, h * 0.42f)
                for (i in 0 until 110) {
                    val a = Painter.hash(i) * 6.2832f
                    val sp = 0.3f + Painter.hash(i, 2f) * 0.9f
                    val d = (Painter.frac(Painter.hash(i, 5f) + t * sp * 0.6f)) * max(w, h) * 0.8f
                    val len = d * 0.18f * (0.5f + seg(t, 0f, 1.2f))
                    val dir = Offset(cos(a), sin(a))
                    drawLine(Color.White, c + dir * d, c + dir * (d + len), 2f + d / w * 3f, StrokeCap.Round, alpha = warpA * min(1f, d / (w * 0.1f)))
                }
            }
            // Earth rises with a sunrise flare
            val rise = ease(seg(t, 0.9f, 2.6f))
            if (rise > 0f) {
                translate(0f, (1f - rise) * h * 0.55f) {
                    painter.drawSky(this, 36000f, level, t)
                    painter.drawEarth(this, 33000f, level, t, forceAlpha = rise)
                }
            }
            // light sweep
            val sweep = seg(t, 2.4f, 3.4f)
            if (sweep in 0.01f..0.99f) {
                val x = -w * 0.5f + sweep * w * 2f
                drawRect(Brush.linearGradient(listOf(Color.Transparent, Color(0x33FFFFFF), Color.Transparent), Offset(x - w * 0.3f, 0f), Offset(x + w * 0.3f, h * 0.3f)))
            }
            // diver streak
            val dp = seg(t, 1.9f, 3.3f)
            if (dp > 0f) {
                val x = w * (0.95f - 0.45f * ease(dp))
                val y = h * (-0.1f + 0.62f * ease(dp))
                val chute = seg(t, 3.1f, 3.7f)
                if (chute < 1f) {
                    for (k in 1..6) drawLine(Color.White, Offset(x + k * w * 0.03f, y - k * h * 0.035f), Offset(x + k * w * 0.05f, y - k * h * 0.06f), 3f, StrokeCap.Round, alpha = 0.5f * (1f - chute) / k)
                }
                val bob = sin(t * 2f) * h * 0.006f
                painter.drawDiver(this, x, y + bob, w * (0.07f + 0.05f * ease(dp)), -20f * (1f - chute), t, chute)
            }
            // vignette
            drawRect(Brush.radialGradient(listOf(Color.Transparent, Color(0xAA000000)), Offset(w / 2, h / 2), max(w, h) * 0.75f))
        }
        val t by clock
        Column(
            Modifier.fillMaxSize().padding(top = 90.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val word = "STRATODIVE"
            Row(horizontalArrangement = Arrangement.Center) {
                word.forEachIndexed { i, ch ->
                    val p = seg(t, 2.3f + i * 0.07f, 2.3f + i * 0.07f + 0.45f)
                    val s = if (p < 0.7f) ease(p / 0.7f) * 1.18f else 1.18f - 0.18f * ease((p - 0.7f) / 0.3f)
                    Box(Modifier.scale(s).alpha(min(1f, p * 3f))) { Title3D(ch.toString(), 44.sp) }
                }
            }
            Spacer(Modifier.height(6.dp))
            BasicText(
                "FREEFALL  ODYSSEY",
                Modifier.alpha(seg(t, 3.2f, 3.8f)),
                style = TextStyle(color = Color(0xFFFFD27A), fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 6.sp, shadow = Shadow(Color.Black, Offset(0f, 3f), 6f))
            )
            Spacer(Modifier.height(14.dp))
            Label("From the edge of space to a perfect landing", 14.sp, Modifier.alpha(seg(t, 3.9f, 4.5f)), color = Color(0xCCFFFFFF), weight = FontWeight.Medium)
        }
    }
}
