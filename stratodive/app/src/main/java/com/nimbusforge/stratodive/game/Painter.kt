package com.nimbusforge.stratodive.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Procedural "cartoon 3D" painter: every object is drawn from shapes and gradients,
 * so the game ships without sprite images.
 */
class Painter {
    private val path = Path()
    private val path2 = Path()
    private val clip = Path()

    companion object {
        val Orange = Color(0xFFFF7A1A)
        val OrangeDark = Color(0xFFD9480F)
        val OrangeLight = Color(0xFFFFA65C)
        val Teal = Color(0xFF22D3C5)
        val TealDark = Color(0xFF0E9C93)
        val Suit = Color(0xFFFF6F1F)
        val Glove = Color(0xFF2B2B33)
        val Skin = Color(0xFFFFC9A0)
        private val canopyColors = listOf(
            Color(0xFFF5F7FA), Orange, Teal, Orange, Color(0xFFF5F7FA), Teal, Orange, Color(0xFFF5F7FA)
        )

        fun frac(x: Float) = x - floor(x)
        fun hash(i: Int, k: Float = 0f) = frac(sin(i * 12.9898f + k * 78.233f) * 43758.547f)
    }

    // ======================= SKY =======================
    fun skyTop(alt: Float, level: Level): Color {
        val c = when {
            alt >= 30000 -> lerp(Color(0xFF071232), Color(0xFF02030A), ((alt - 30000) / 9000).coerceIn(0f, 1f))
            alt >= 15000 -> lerp(Color(0xFF123A8C), Color(0xFF071232), (alt - 15000) / 15000)
            alt >= 6000 -> lerp(Color(0xFF2A6BD6), Color(0xFF123A8C), (alt - 6000) / 9000)
            else -> lerp(Color(0xFF4A9BF2), Color(0xFF2A6BD6), alt / 6000)
        }
        return if (level.night) lerp(c, Color(0xFF070A22), 0.75f) else c
    }

    fun skyBottom(alt: Float, level: Level): Color {
        val c = when {
            alt >= 30000 -> lerp(Color(0xFF1B3F8F), Color(0xFF0B1640), ((alt - 30000) / 9000).coerceIn(0f, 1f))
            alt >= 15000 -> lerp(Color(0xFF3F7DD8), Color(0xFF1B3F8F), (alt - 15000) / 15000)
            alt >= 6000 -> lerp(Color(0xFF7CC0F7), Color(0xFF3F7DD8), (alt - 6000) / 9000)
            else -> lerp(level.skyTint, Color(0xFF7CC0F7), alt / 6000)
        }
        return if (level.night) lerp(c, level.skyTint, 0.55f) else c
    }

    fun drawSky(ds: DrawScope, alt: Float, level: Level, t: Float) = with(ds) {
        val w = size.width; val h = size.height
        drawRect(Brush.verticalGradient(listOf(skyTop(alt, level), skyBottom(alt, level)), 0f, h))
        // stars
        val starA = if (level.night) 1f else ((alt - 11000) / 12000).coerceIn(0f, 1f)
        if (starA > 0.01f) {
            for (i in 0 until 70) {
                val x = hash(i) * w
                val y = hash(i, 3.1f) * h * 0.8f
                val tw = 0.55f + 0.45f * sin(t * (1.5f + hash(i, 7f) * 3f) + i)
                val r = w * (0.0016f + hash(i, 5f) * 0.0028f)
                drawCircle(Color.White, r, Offset(x, y), alpha = starA * tw)
            }
        }
        if (level.aurora) drawAurora(this, t)
    }

    private fun drawAurora(ds: DrawScope, t: Float) = with(ds) {
        val w = size.width; val h = size.height
        for (band in 0 until 3) {
            path.reset()
            val base = h * (0.12f + band * 0.07f)
            path.moveTo(0f, base)
            var x = 0f
            while (x <= w) {
                path.lineTo(x, base + sin(x / w * 6f + t * 0.7f + band) * h * 0.035f)
                x += w / 24f
            }
            path.lineTo(w, base + h * 0.16f); path.lineTo(0f, base + h * 0.16f); path.close()
            val c1 = if (band == 1) Color(0xFFB57BFF) else Color(0xFF4DFFB0)
            drawPath(path, Brush.verticalGradient(listOf(c1.copy(alpha = 0.0f), c1.copy(alpha = 0.32f), c1.copy(alpha = 0f)), base - h * 0.02f, base + h * 0.16f))
        }
    }

    /** Curved planet seen from altitude; fades out as the diver drops below the cloud layers. */
    fun drawEarth(ds: DrawScope, alt: Float, level: Level, t: Float, forceAlpha: Float = -1f) = with(ds) {
        val w = size.width; val h = size.height
        val ev = if (forceAlpha >= 0f) forceAlpha else ((alt - 10500f) / 6000f).coerceIn(0f, 1f)
        if (ev <= 0.01f) return@with
        val f = ((39000f - alt) / 31000f).coerceIn(0f, 1f)
        val r = w * (1.05f + f * 5.5f)
        val horizon = h * (0.64f - f * 0.30f)
        val c = Offset(w / 2f, horizon + r)
        val glow = w * 0.07f
        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFF7FD3FF), (r / (r + glow)) to Color(0xFF9EE0FF).copy(alpha = 0.9f), 1f to Color.Transparent,
                center = c, radius = r + glow
            ), r + glow, c, alpha = ev
        )
        drawCircle(
            Brush.radialGradient(
                0f to Color(0xFF0A2F7A), 0.9f to Color(0xFF145DB8), 0.975f to Color(0xFF3E94E8), 1f to Color(0xFFA8E2FF),
                center = c, radius = r
            ), r, c, alpha = ev
        )
        clip.reset()
        clip.addOval(androidx.compose.ui.geometry.Rect(c, r))
        clipPath(clip) {
            // continents and cloud swirls drifting slowly
            for (i in 0 until 7) {
                val sx = frac(hash(i, 2f) + t * 0.006f) * w * 1.6f - w * 0.3f
                val sy = horizon + h * (0.02f + hash(i, 4f) * 0.32f)
                val depth = ((sy - horizon) / (h * 0.35f)).coerceIn(0.15f, 1f)
                val ww = w * (0.18f + hash(i, 6f) * 0.3f) * depth
                val green = if (i % 3 == 0) Color(0xFFC9A66B) else Color(0xFF4F9A4A)
                drawOval(green, Offset(sx - ww / 2, sy - ww * 0.18f * depth), Size(ww, ww * 0.36f * depth), alpha = ev * 0.85f)
                drawOval(lerp(green, Color(0xFF2E6B35), 0.4f), Offset(sx - ww * 0.3f, sy - ww * 0.05f), Size(ww * 0.5f, ww * 0.16f * depth), alpha = ev * 0.6f)
            }
            for (i in 0 until 10) {
                val sx = frac(hash(i, 9f) + t * 0.011f) * w * 1.6f - w * 0.3f
                val sy = horizon + h * (0.01f + hash(i, 11f) * 0.36f)
                val depth = ((sy - horizon) / (h * 0.35f)).coerceIn(0.1f, 1f)
                val ww = w * (0.12f + hash(i, 13f) * 0.25f) * depth
                drawOval(Color.White, Offset(sx - ww / 2, sy - ww * 0.1f), Size(ww, ww * 0.22f * depth + 2f), alpha = ev * 0.55f)
            }
            // atmospheric haze toward horizon
            drawRect(
                Brush.verticalGradient(listOf(Color(0xFFBDE8FF).copy(alpha = 0.75f), Color.Transparent), horizon, horizon + h * 0.12f),
                Offset(0f, horizon), Size(w, h * 0.12f), alpha = ev
            )
        }
        // sun flare on the horizon
        val sunA = ev * (if (level.night) 0.25f else if (level.number >= 9) 1f else 0.6f)
        val sc = Offset(w * 0.8f, horizon + h * 0.005f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF4D6), Color(0xFFFFB347).copy(alpha = 0.6f), Color.Transparent), sc, w * 0.38f), w * 0.38f, sc, alpha = sunA)
        drawCircle(Color.White, w * 0.03f, sc, alpha = sunA)
    }

    // ======================= CLOUDS =======================
    fun drawCloud(ds: DrawScope, cx: Float, cy: Float, s: Float, alpha: Float, dark: Boolean = false) = with(ds) {
        if (alpha <= 0.01f) return@with
        val top = if (dark) Color(0xFF8A93A8) else Color.White
        val bottom = if (dark) Color(0xFF3B4256) else Color(0xFFC7D7EC)
        val shadow = if (dark) Color(0xFF272C3B) else Color(0xFF9FB4D3)
        drawOval(shadow, Offset(cx - s * 1.15f, cy - s * 0.05f), Size(s * 2.3f, s * 0.75f), alpha = alpha * 0.55f)
        val puffs = arrayOf(
            floatArrayOf(-0.7f, 0.05f, 0.45f), floatArrayOf(-0.25f, -0.25f, 0.62f),
            floatArrayOf(0.35f, -0.15f, 0.55f), floatArrayOf(0.8f, 0.1f, 0.38f), floatArrayOf(0.05f, 0.12f, 0.5f)
        )
        for (p in puffs) {
            val c = Offset(cx + p[0] * s, cy + p[1] * s)
            val r = p[2] * s
            drawCircle(
                Brush.radialGradient(listOf(top, lerp(top, bottom, 0.45f), bottom), Offset(c.x - r * 0.3f, c.y - r * 0.45f), r * 1.5f),
                r, c, alpha = alpha
            )
        }
    }

    // ======================= DIVER =======================
    /**
     * Cartoon skydiver matching the logo: orange striped suit, helmet with goggles,
     * spread-eagle pose; [canopy] 0..1 opens the parachute.
     */
    fun drawDiver(ds: DrawScope, cx: Float, cy: Float, s: Float, tilt: Float, flapT: Float, canopy: Float, alpha: Float = 1f) = with(ds) {
        val u = s / 10f
        rotate(tilt, Offset(cx, cy)) {
            translate(cx, cy) {
                if (canopy > 0.01f) drawCanopy(this, u, canopy, flapT, alpha)
                val flap = sin(flapT * 9f) * u * (if (canopy > 0.5f) 0.25f else 0.7f)
                val armUp = if (canopy > 0.5f) 1f else 0f
                // legs
                for (side in intArrayOf(-1, 1)) {
                    val hip = Offset(side * 1.6f * u, 3.6f * u)
                    val knee = Offset(side * 3.8f * u, 6.8f * u + flap * 0.4f)
                    val foot = Offset(side * 5.0f * u, 9.4f * u - flap * 0.3f)
                    drawLine(OrangeDark, hip, knee, 3.4f * u, StrokeCap.Round, alpha = alpha)
                    drawLine(Suit, hip.copy(y = hip.y - 0.2f * u), knee.copy(y = knee.y - 0.2f * u), 2.9f * u, StrokeCap.Round, alpha = alpha)
                    drawLine(OrangeDark, knee, foot, 3.2f * u, StrokeCap.Round, alpha = alpha)
                    drawLine(Suit, knee.copy(y = knee.y - 0.2f * u), foot.copy(y = foot.y - 0.2f * u), 2.7f * u, StrokeCap.Round, alpha = alpha)
                    drawLine(Color.White, Offset(knee.x - side * 0.2f * u, knee.y - 1.2f * u), Offset(knee.x + side * 0.4f * u, knee.y + 0.9f * u), 0.9f * u, StrokeCap.Round, alpha = alpha * 0.9f)
                    drawOval(Glove, Offset(foot.x - 1.4f * u, foot.y - 0.9f * u), Size(2.8f * u, 2.0f * u), alpha = alpha)
                    drawOval(Color(0xFF55556A), Offset(foot.x - 0.9f * u, foot.y - 0.8f * u), Size(1.4f * u, 0.7f * u), alpha = alpha)
                }
                // arms
                for (side in intArrayOf(-1, 1)) {
                    val sh = Offset(side * 2.4f * u, -2.6f * u)
                    val el = if (armUp > 0f) Offset(side * 3.2f * u, -5.4f * u) else Offset(side * 5.2f * u, -3.4f * u - flap * 0.5f)
                    val hand = if (armUp > 0f) Offset(side * 2.4f * u, -8.6f * u) else Offset(side * 7.6f * u, -6.2f * u - flap)
                    drawLine(OrangeDark, sh, el, 3.1f * u, StrokeCap.Round, alpha = alpha)
                    drawLine(Suit, sh.copy(y = sh.y - 0.25f * u), el.copy(y = el.y - 0.25f * u), 2.6f * u, StrokeCap.Round, alpha = alpha)
                    drawLine(OrangeDark, el, hand, 2.8f * u, StrokeCap.Round, alpha = alpha)
                    drawLine(Suit, el.copy(y = el.y - 0.2f * u), hand.copy(y = hand.y - 0.2f * u), 2.3f * u, StrokeCap.Round, alpha = alpha)
                    val mid = Offset((sh.x + el.x) / 2, (sh.y + el.y) / 2)
                    drawCircle(Color.White, 0.75f * u, mid, alpha = alpha * 0.95f)
                    drawCircle(Glove, 1.45f * u, hand, alpha = alpha)
                    drawCircle(Color(0xFF4A4A5A), 0.6f * u, Offset(hand.x - 0.4f * u, hand.y - 0.5f * u), alpha = alpha)
                }
                // torso
                drawRoundRect(
                    Brush.horizontalGradient(listOf(OrangeLight, Suit, OrangeDark), -3.2f * u, 3.2f * u),
                    Offset(-3.2f * u, -4.2f * u), Size(6.4f * u, 9.4f * u), CornerRadius(2.6f * u), alpha = alpha
                )
                drawRect(Color.White, Offset(-3.1f * u, -0.6f * u), Size(6.2f * u, 1.3f * u), alpha = alpha * 0.95f)
                drawLine(Color(0xFFB8860B), Offset(0f, -3.8f * u), Offset(0f, 4.6f * u), 0.25f * u, alpha = alpha)
                // harness
                for (side in intArrayOf(-1, 1)) {
                    drawLine(Color(0xFF26262E), Offset(side * 1.9f * u, -4.1f * u), Offset(side * 1.6f * u, 4.6f * u), 0.9f * u, StrokeCap.Round, alpha = alpha)
                    drawRoundRect(Color(0xFFCFD8DC), Offset(side * 1.75f * u - 0.65f * u, 1.6f * u), Size(1.3f * u, 1.0f * u), CornerRadius(0.25f * u), alpha = alpha)
                }
                drawLine(Color(0xFF26262E), Offset(-2.6f * u, -1.9f * u), Offset(2.6f * u, -1.9f * u), 0.8f * u, alpha = alpha)
                drawLine(Color(0xFF26262E), Offset(-2.9f * u, 3.9f * u), Offset(2.9f * u, 3.9f * u), 0.9f * u, alpha = alpha)
                // head + helmet
                val hc = Offset(0f, -7.6f * u)
                val hr = 3.6f * u
                drawCircle(Brush.radialGradient(listOf(OrangeLight, Orange, OrangeDark), Offset(hc.x - hr * 0.35f, hc.y - hr * 0.45f), hr * 1.5f), hr, hc, alpha = alpha)
                clip.reset(); clip.addOval(androidx.compose.ui.geometry.Rect(hc, hr))
                clipPath(clip) {
                    drawRect(Color.White, Offset(-0.9f * u, hc.y - hr), Size(1.8f * u, hr * 1.2f), alpha = alpha * 0.95f)
                }
                // face
                drawOval(Skin, Offset(-2.6f * u, -8.2f * u), Size(5.2f * u, 4.9f * u), alpha = alpha)
                drawCircle(Color(0xFFFF9E9E), 0.6f * u, Offset(-1.7f * u, -5.5f * u), alpha = alpha * 0.6f)
                drawCircle(Color(0xFFFF9E9E), 0.6f * u, Offset(1.7f * u, -5.5f * u), alpha = alpha * 0.6f)
                // goggles
                drawRoundRect(Color(0xFF2C2C36), Offset(-3.5f * u, -8.6f * u), Size(7f * u, 2.6f * u), CornerRadius(1.3f * u), alpha = alpha)
                for (side in intArrayOf(-1, 1)) {
                    val lc = Offset(side * 1.5f * u, -7.3f * u)
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFEFFBFF), Color(0xFF9FD9F2), Color(0xFF4C8FB0)), Offset(lc.x - 0.4f * u, lc.y - 0.4f * u), 1.6f * u), 1.15f * u, lc, alpha = alpha)
                    drawCircle(Color(0xFF6B3E1F), 0.48f * u, Offset(lc.x, lc.y + 0.15f * u), alpha = alpha)
                    drawCircle(Color.White, 0.18f * u, Offset(lc.x - 0.2f * u, lc.y - 0.05f * u), alpha = alpha)
                }
                // smile
                path.reset()
                path.moveTo(-1.3f * u, -5.0f * u)
                path.quadraticTo(0f, -3.4f * u, 1.3f * u, -5.0f * u)
                path.close()
                drawPath(path, Color(0xFF8E2B2B), alpha = alpha)
                drawRect(Color.White, Offset(-1.0f * u, -5.0f * u), Size(2.0f * u, 0.4f * u), alpha = alpha)
            }
        }
    }

    private fun drawCanopy(ds: DrawScope, u: Float, open: Float, t: Float, alpha: Float) = with(ds) {
        val ease = 1f - (1f - open) * (1f - open)
        val halfW = 14f * u * (0.25f + 0.75f * ease)
        val hgt = 7.5f * u * (0.4f + 0.6f * ease)
        val cy = -24f * u * (0.55f + 0.45f * ease) + sin(t * 2.2f) * 0.4f * u
        val shoulders = arrayOf(Offset(-2.4f * u, -3.2f * u), Offset(2.4f * u, -3.2f * u))
        val cells = canopyColors.size
        // suspension lines
        for (i in 0..cells) {
            val x = -halfW + 2 * halfW * i / cells
            val yb = cy + bottomCurve(x / halfW, hgt)
            val target = if (x < 0) shoulders[0] else shoulders[1]
            drawLine(Color(0xFFE6E6EE), Offset(x, yb), target, 0.22f * u, alpha = alpha * 0.9f)
        }
        for (i in 0 until cells) {
            val x0 = -halfW + 2 * halfW * i / cells
            val x1 = -halfW + 2 * halfW * (i + 1) / cells
            path.reset()
            val steps = 6
            for (k in 0..steps) {
                val x = x0 + (x1 - x0) * k / steps
                val y = cy + topCurve(x / halfW, hgt)
                if (k == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            for (k in steps downTo 0) {
                val x = x0 + (x1 - x0) * k / steps
                val n = (k.toFloat() / steps - 0.5f) * 2f
                val y = cy + bottomCurve(x / halfW, hgt) - (1f - n * n) * 0.9f * u
                path.lineTo(x, y)
            }
            path.close()
            val base = canopyColors[i]
            drawPath(path, Brush.verticalGradient(listOf(lerp(base, Color.White, 0.25f), base, lerp(base, Color.Black, 0.28f)), cy - hgt, cy + hgt * 0.35f), alpha = alpha)
            drawPath(path, Color(0x33000000), style = Stroke(0.18f * u), alpha = alpha)
        }
        // glossy highlight
        drawOval(Color.White, Offset(-halfW * 0.55f, cy - hgt * 0.78f), Size(halfW * 0.7f, hgt * 0.18f), alpha = alpha * 0.35f)
    }

    private fun topCurve(n: Float, h: Float): Float = -h * sqrt((1f - n * n).coerceAtLeast(0f)) * 0.95f + h * 0.15f
    private fun bottomCurve(n: Float, h: Float): Float = h * 0.32f - h * 0.18f * n * n

    // ======================= OBSTACLES =======================
    fun drawObstacle(ds: DrawScope, o: Obstacle, t: Float, w: Float) = with(ds) {
        when (o.type) {
            ObType.METEOR -> drawMeteor(this, o)
            ObType.SATELLITE -> drawSatellite(this, o)
            ObType.BALLOON -> drawBalloon(this, o)
            ObType.JET -> drawJet(this, o, t, w)
            ObType.STORM -> drawStorm(this, o, t)
            ObType.BIRDS -> drawBirds(this, o, t)
            ObType.HOT_AIR -> drawHotAir(this, o)
            ObType.DRONE -> drawDrone(this, o, t)
        }
    }

    private fun drawMeteor(ds: DrawScope, o: Obstacle) = with(ds) {
        val r = o.r
        // fiery trail (meteor rises relative to the diver, trail points down)
        path.reset()
        path.moveTo(o.x - r * 0.8f, o.y)
        path.lineTo(o.x - o.vx * 0.5f, o.y + r * 5f)
        path.lineTo(o.x + r * 0.8f, o.y)
        path.close()
        drawPath(path, Brush.verticalGradient(listOf(Color(0xFFFFE082), Color(0xFFFF7043).copy(alpha = 0.7f), Color.Transparent), o.y, o.y + r * 5f))
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFB74D).copy(alpha = 0.7f), Color.Transparent), Offset(o.x, o.y), r * 1.8f), r * 1.8f, Offset(o.x, o.y))
        rotate(o.rot, Offset(o.x, o.y)) {
            path.reset()
            for (i in 0 until 9) {
                val a = i / 9f * 2f * PI.toFloat()
                val rr = r * (0.78f + hash(i, o.seed) * 0.32f)
                val x = o.x + cos(a) * rr; val y = o.y + sin(a) * rr
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, Brush.radialGradient(listOf(Color(0xFFA1887F), Color(0xFF6D4C41), Color(0xFF3E2723)), Offset(o.x - r * 0.3f, o.y - r * 0.3f), r * 1.4f))
            drawCircle(Color(0xFF4E342E), r * 0.2f, Offset(o.x + r * 0.25f, o.y - r * 0.1f))
            drawCircle(Color(0xFF4E342E), r * 0.13f, Offset(o.x - r * 0.3f, o.y + r * 0.3f))
            drawPath(path, Color(0xFFFF8A50), style = Stroke(r * 0.08f), alpha = 0.8f)
        }
    }

    private fun drawSatellite(ds: DrawScope, o: Obstacle) = with(ds) {
        val r = o.r
        rotate(o.rot, Offset(o.x, o.y)) {
            for (side in intArrayOf(-1, 1)) {
                val left = if (side < 0) o.x - r * 1.25f else o.x + r * 0.35f
                drawLine(Color(0xFFB0BEC5), Offset(o.x, o.y), Offset(left + r * 0.45f, o.y), r * 0.06f)
                drawRect(Brush.linearGradient(listOf(Color(0xFF42A5F5), Color(0xFF0D47A1)), Offset(left, o.y - r * 0.32f), Offset(left + r * 0.9f, o.y + r * 0.32f)), Offset(left, o.y - r * 0.32f), Size(r * 0.9f, r * 0.64f))
                for (k in 1..3) drawLine(Color(0x88E3F2FD), Offset(left + r * 0.225f * k, o.y - r * 0.32f), Offset(left + r * 0.225f * k, o.y + r * 0.32f), r * 0.025f)
                drawLine(Color(0x88E3F2FD), Offset(left, o.y), Offset(left + r * 0.9f, o.y), r * 0.025f)
            }
            drawRoundRect(Brush.linearGradient(listOf(Color(0xFFFFE082), Color(0xFFFFB300), Color(0xFFB8860B)), Offset(o.x - r * 0.35f, o.y - r * 0.35f), Offset(o.x + r * 0.35f, o.y + r * 0.35f)), Offset(o.x - r * 0.35f, o.y - r * 0.38f), Size(r * 0.7f, r * 0.76f), CornerRadius(r * 0.08f))
            drawLine(Color(0xFFCFD8DC), Offset(o.x, o.y - r * 0.38f), Offset(o.x, o.y - r * 0.7f), r * 0.05f)
            drawCircle(Color(0xFFECEFF1), r * 0.14f, Offset(o.x, o.y - r * 0.75f))
            drawCircle(Color(0xFFFF5252), r * 0.06f, Offset(o.x + r * 0.15f, o.y + r * 0.15f))
        }
    }

    private fun drawBalloon(ds: DrawScope, o: Obstacle) = with(ds) {
        val r = o.r
        drawLine(Color(0xFFECEFF1), Offset(o.x, o.y + r), Offset(o.x, o.y + r * 2.2f), r * 0.03f)
        drawRoundRect(Color(0xFFFF7043), Offset(o.x - r * 0.15f, o.y + r * 2.2f), Size(r * 0.3f, r * 0.25f), CornerRadius(r * 0.04f))
        drawCircle(Brush.radialGradient(listOf(Color.White, Color(0xFFE3EAF0), Color(0xFFAAB8C4)), Offset(o.x - r * 0.35f, o.y - r * 0.4f), r * 1.6f), r, Offset(o.x, o.y))
        drawOval(Color.White, Offset(o.x - r * 0.6f, o.y - r * 0.7f), Size(r * 0.45f, r * 0.3f), alpha = 0.8f)
    }

    private fun drawJet(ds: DrawScope, o: Obstacle, t: Float, w: Float) = with(ds) {
        if (o.warn > 0f) {
            val ex = if (o.vx > 0) w * 0.07f else w * 0.93f
            val pulse = 0.55f + 0.45f * sin(t * 18f)
            path.reset()
            val s = w * 0.045f
            path.moveTo(ex, o.y - s); path.lineTo(ex + s, o.y + s * 0.8f); path.lineTo(ex - s, o.y + s * 0.8f); path.close()
            drawPath(path, Color(0xFFFF3D3D), alpha = pulse)
            drawLine(Color.White, Offset(ex, o.y - s * 0.45f), Offset(ex, o.y + s * 0.25f), s * 0.18f, StrokeCap.Round)
            drawCircle(Color.White, s * 0.1f, Offset(ex, o.y + s * 0.52f))
            return@with
        }
        val dir = if (o.vx > 0) 1f else -1f
        val L = o.r
        // contrail
        drawLine(
            Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0f), Color.White.copy(alpha = 0.7f)), o.x - dir * L * 3.5f, o.x - dir * L * 0.4f),
            Offset(o.x - dir * L * 3.5f, o.y), Offset(o.x - dir * L * 0.4f, o.y), L * 0.08f
        )
        scale(dir, 1f, Offset(o.x, o.y)) {
            // rear wing + tail
            path.reset()
            path.moveTo(o.x - L * 0.42f, o.y - L * 0.04f); path.lineTo(o.x - L * 0.58f, o.y - L * 0.36f)
            path.lineTo(o.x - L * 0.47f, o.y - L * 0.36f); path.lineTo(o.x - L * 0.25f, o.y - L * 0.05f); path.close()
            drawPath(path, Color(0xFF90A4AE))
            path.reset()
            path.moveTo(o.x + L * 0.05f, o.y); path.lineTo(o.x - L * 0.2f, o.y + L * 0.34f)
            path.lineTo(o.x - L * 0.08f, o.y + L * 0.34f); path.lineTo(o.x + L * 0.25f, o.y); path.close()
            drawPath(path, Brush.verticalGradient(listOf(Color(0xFFB0BEC5), Color(0xFF607D8B)), o.y, o.y + L * 0.34f))
            drawRoundRect(
                Brush.verticalGradient(listOf(Color.White, Color(0xFFDDE3E8), Color(0xFF8D9BA6)), o.y - L * 0.09f, o.y + L * 0.09f),
                Offset(o.x - L * 0.55f, o.y - L * 0.09f), Size(L * 1.1f, L * 0.18f), CornerRadius(L * 0.09f)
            )
            drawLine(Color(0xFFFF7A1A), Offset(o.x - L * 0.5f, o.y + L * 0.02f), Offset(o.x + L * 0.45f, o.y + L * 0.02f), L * 0.025f)
            for (k in 0 until 8) drawCircle(Color(0xFF1E5AA8), L * 0.014f, Offset(o.x - L * 0.3f + k * L * 0.075f, o.y - L * 0.03f))
            drawOval(Color(0xFF1E3A5F), Offset(o.x + L * 0.38f, o.y - L * 0.065f), Size(L * 0.12f, L * 0.06f))
            drawRoundRect(Color(0xFF78909C), Offset(o.x - L * 0.08f, o.y + L * 0.1f), Size(L * 0.2f, L * 0.08f), CornerRadius(L * 0.04f))
        }
    }

    private fun drawStorm(ds: DrawScope, o: Obstacle, t: Float) = with(ds) {
        val cyc = frac((t + o.seed) / 1.7f)
        if (cyc < 0.16f) {
            path.reset()
            var x = o.x + (hash(floor((t + o.seed) / 1.7f).toInt()) - 0.5f) * o.r
            var y = o.y + o.r * 0.25f
            path.moveTo(x, y)
            for (k in 0 until 5) {
                x += (if (k % 2 == 0) 1f else -1f) * o.r * 0.22f
                y += o.r * 0.32f
                path.lineTo(x, y)
            }
            drawPath(path, Color(0xFFFFF59D), style = Stroke(o.r * 0.07f, cap = StrokeCap.Round))
            drawPath(path, Color.White, style = Stroke(o.r * 0.025f, cap = StrokeCap.Round))
            drawCircle(Brush.radialGradient(listOf(Color(0x66FFF9C4), Color.Transparent), Offset(o.x, o.y), o.r * 1.6f), o.r * 1.6f, Offset(o.x, o.y))
        }
        drawCloud(this, o.x, o.y, o.r, 0.97f, dark = true)
    }

    private fun drawBirds(ds: DrawScope, o: Obstacle, t: Float) = with(ds) {
        val dir = if (o.vx > 0) 1f else -1f
        val offs = arrayOf(floatArrayOf(0f, 0f), floatArrayOf(-0.9f, -0.55f), floatArrayOf(-0.9f, 0.55f))
        for ((i, of) in offs.withIndex()) {
            val bx = o.x + of[0] * o.r * dir
            val by = o.y + of[1] * o.r
            val s = o.r * 0.55f
            val f = sin(t * 13f + i * 1.7f + o.seed) * s * 0.6f
            path.reset()
            path.moveTo(bx - s, by - f)
            path.quadraticTo(bx - s * 0.4f, by - s * 0.3f, bx, by + s * 0.05f)
            path.quadraticTo(bx + s * 0.4f, by - s * 0.3f, bx + s, by - f)
            drawPath(path, Color(0xFF263238), style = Stroke(s * 0.22f, cap = StrokeCap.Round))
            drawOval(Color(0xFF37474F), Offset(bx - s * 0.25f, by - s * 0.08f), Size(s * 0.5f, s * 0.24f))
            drawCircle(Color(0xFFFFA000), s * 0.07f, Offset(bx + dir * s * 0.28f, by + s * 0.02f))
        }
    }

    private fun drawHotAir(ds: DrawScope, o: Obstacle) = with(ds) {
        val r = o.r
        val c = Offset(o.x, o.y - r * 0.2f)
        path.reset()
        path.moveTo(c.x - r * 0.35f, c.y + r * 1.05f)
        path.cubicTo(c.x - r * 1.3f, c.y + r * 0.2f, c.x - r * 1.0f, c.y - r * 1.05f, c.x, c.y - r * 1.05f)
        path.cubicTo(c.x + r * 1.0f, c.y - r * 1.05f, c.x + r * 1.3f, c.y + r * 0.2f, c.x + r * 0.35f, c.y + r * 1.05f)
        path.close()
        val stripes = arrayOf(Color(0xFFE53935), Color(0xFFFFCA28), Color(0xFF1E88E5), Color(0xFFFFCA28), Color(0xFFE53935))
        clipPath(path) {
            val sw = r * 2.2f / stripes.size
            for ((i, col) in stripes.withIndex()) {
                drawRect(col, Offset(c.x - r * 1.1f + i * sw, c.y - r * 1.1f), Size(sw + 1f, r * 2.3f))
            }
            drawRect(Brush.horizontalGradient(listOf(Color(0x55FFFFFF), Color.Transparent, Color(0x66000000)), c.x - r, c.x + r), Offset(c.x - r * 1.2f, c.y - r * 1.2f), Size(r * 2.4f, r * 2.4f))
        }
        drawLine(Color(0xFF6D4C41), Offset(c.x - r * 0.33f, c.y + r * 1.05f), Offset(c.x - r * 0.2f, c.y + r * 1.4f), r * 0.03f)
        drawLine(Color(0xFF6D4C41), Offset(c.x + r * 0.33f, c.y + r * 1.05f), Offset(c.x + r * 0.2f, c.y + r * 1.4f), r * 0.03f)
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFA1887F), Color(0xFF5D4037)), c.y + r * 1.4f, c.y + r * 1.7f), Offset(c.x - r * 0.24f, c.y + r * 1.4f), Size(r * 0.48f, r * 0.3f), CornerRadius(r * 0.05f))
    }

    private fun drawDrone(ds: DrawScope, o: Obstacle, t: Float) = with(ds) {
        val r = o.r
        for (sx in intArrayOf(-1, 1)) {
            val armEnd = Offset(o.x + sx * r * 0.95f, o.y - r * 0.25f)
            drawLine(Color(0xFF455A64), Offset(o.x, o.y), armEnd, r * 0.12f, StrokeCap.Round)
            val spin = abs(sin(t * 40f + sx))
            drawOval(Color.White, Offset(armEnd.x - r * 0.55f, armEnd.y - r * 0.12f), Size(r * 1.1f, r * 0.2f), alpha = 0.35f + 0.25f * spin)
            drawCircle(Color(0xFF263238), r * 0.1f, armEnd)
        }
        drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF78909C), Color(0xFF37474F)), o.y - r * 0.25f, o.y + r * 0.25f), Offset(o.x - r * 0.45f, o.y - r * 0.22f), Size(r * 0.9f, r * 0.44f), CornerRadius(r * 0.15f))
        drawCircle(Color(0xFF111111), r * 0.13f, Offset(o.x, o.y + r * 0.22f))
        val blink = if (frac(t * 1.5f) < 0.5f) 1f else 0.25f
        drawCircle(Color(0xFFFF1744), r * 0.08f, Offset(o.x - r * 0.3f, o.y), alpha = blink)
        drawCircle(Color(0xFF00E676), r * 0.08f, Offset(o.x + r * 0.3f, o.y), alpha = 1.2f - blink)
    }

    // ======================= COLLECTIBLES =======================
    fun drawItem(ds: DrawScope, c: Collectible, t: Float) = with(ds) {
        val center = Offset(c.x, c.y + sin(t * 3f + c.seed) * c.r * 0.15f)
        when (c.type) {
            ColType.STAR -> {
                drawCircle(Brush.radialGradient(listOf(Color(0x88FFE57F), Color.Transparent), center, c.r * 2f), c.r * 2f, center)
                rotate(t * 70f + c.seed * 30f, center) {
                    starPath(center, c.r, c.r * 0.45f)
                    drawPath(path, Brush.linearGradient(listOf(Color(0xFFFFF9C4), Color(0xFFFFC107), Color(0xFFFF8F00)), Offset(center.x - c.r, center.y - c.r), Offset(center.x + c.r, center.y + c.r)))
                    drawPath(path, Color(0xFFFFF8E1), style = Stroke(c.r * 0.08f))
                }
            }
            ColType.RING -> {
                val wob = 1f + sin(t * 4f + c.seed) * 0.04f
                val rw = c.r * wob
                drawOval(Brush.radialGradient(listOf(Color(0x55FFE082), Color.Transparent), center, rw * 1.4f), Offset(center.x - rw * 1.3f, center.y - rw * 0.55f), Size(rw * 2.6f, rw * 1.1f))
                drawOval(Color(0xFFB8860B), Offset(center.x - rw, center.y - rw * 0.32f + c.r * 0.05f), Size(rw * 2f, rw * 0.64f), style = Stroke(c.r * 0.2f))
                drawOval(Brush.horizontalGradient(listOf(Color(0xFFFFF59D), Color(0xFFFFC107), Color(0xFFFFE082), Color(0xFFFF8F00)), center.x - rw, center.x + rw), Offset(center.x - rw, center.y - rw * 0.32f), Size(rw * 2f, rw * 0.64f), style = Stroke(c.r * 0.15f))
                drawOval(Color.White, Offset(center.x - rw * 0.7f, center.y - rw * 0.36f), Size(rw * 0.5f, rw * 0.08f), alpha = 0.7f)
            }
            ColType.SHIELD -> {
                drawCircle(Brush.radialGradient(listOf(Color(0xCCFFFFFF), Color(0x9954D8FF), Color(0x5531A8FF)), Offset(center.x - c.r * 0.3f, center.y - c.r * 0.35f), c.r * 1.3f), c.r, center)
                drawCircle(Color(0xFFB3F0FF), c.r, center, style = Stroke(c.r * 0.1f))
                path.reset()
                path.moveTo(center.x, center.y - c.r * 0.55f)
                path.lineTo(center.x + c.r * 0.45f, center.y - c.r * 0.35f)
                path.quadraticTo(center.x + c.r * 0.4f, center.y + c.r * 0.35f, center.x, center.y + c.r * 0.6f)
                path.quadraticTo(center.x - c.r * 0.4f, center.y + c.r * 0.35f, center.x - c.r * 0.45f, center.y - c.r * 0.35f)
                path.close()
                drawPath(path, Color(0xFF1565C0))
                drawPath(path, Color.White, style = Stroke(c.r * 0.08f))
            }
            ColType.HEART -> {
                drawCircle(Brush.radialGradient(listOf(Color(0x77FF8A9E), Color.Transparent), center, c.r * 2f), c.r * 2f, center)
                heartPath(center, c.r)
                drawPath(path, Brush.radialGradient(listOf(Color(0xFFFF8A9E), Color(0xFFE91E63), Color(0xFFAD1457)), Offset(center.x - c.r * 0.3f, center.y - c.r * 0.4f), c.r * 1.5f))
                drawCircle(Color.White, c.r * 0.15f, Offset(center.x - c.r * 0.4f, center.y - c.r * 0.35f), alpha = 0.8f)
            }
        }
    }

    fun starPath(c: Offset, ro: Float, ri: Float) {
        path.reset()
        for (i in 0 until 10) {
            val a = -PI.toFloat() / 2 + i * PI.toFloat() / 5
            val r = if (i % 2 == 0) ro else ri
            val x = c.x + cos(a) * r; val y = c.y + sin(a) * r
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    fun heartPath(c: Offset, r: Float) {
        path.reset()
        path.moveTo(c.x, c.y + r * 0.85f)
        path.cubicTo(c.x - r * 1.4f, c.y - r * 0.1f, c.x - r * 0.7f, c.y - r * 1.1f, c.x, c.y - r * 0.4f)
        path.cubicTo(c.x + r * 0.7f, c.y - r * 1.1f, c.x + r * 1.4f, c.y - r * 0.1f, c.x, c.y + r * 0.85f)
        path.close()
    }

    fun drawStar(ds: DrawScope, c: Offset, r: Float, filled: Boolean) = with(ds) {
        starPath(c, r, r * 0.46f)
        if (filled) {
            drawPath(path, Brush.linearGradient(listOf(Color(0xFFFFF59D), Color(0xFFFFC107), Color(0xFFFF8F00)), Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r)))
            drawPath(path, Color(0xFFB26A00), style = Stroke(r * 0.1f))
        } else {
            drawPath(path, Color(0x55203050))
            drawPath(path, Color(0x88FFFFFF), style = Stroke(r * 0.08f))
        }
    }

    fun drawHeart(ds: DrawScope, c: Offset, r: Float, filled: Boolean) = with(ds) {
        heartPath(c, r)
        if (filled) {
            drawPath(path, Brush.radialGradient(listOf(Color(0xFFFF8A9E), Color(0xFFE91E63), Color(0xFFAD1457)), Offset(c.x - r * 0.3f, c.y - r * 0.4f), r * 1.5f))
            drawCircle(Color.White, r * 0.14f, Offset(c.x - r * 0.4f, c.y - r * 0.35f), alpha = 0.8f)
        } else {
            drawPath(path, Color(0x55000000))
            drawPath(path, Color(0x99FFFFFF), style = Stroke(r * 0.1f))
        }
    }

    // ======================= TERRAIN =======================
    fun drawTerrain(ds: DrawScope, level: Level, landLine: Float, targetX: Float, t: Float, diverX: Float, closeness: Float) = with(ds) {
        val w = size.width; val h = size.height
        val top = landLine - h * 0.075f
        if (top > h + h * 0.25f) return@with
        val night = level.night
        fun nt(c: Color) = if (night) lerp(c, Color(0xFF0E1838), 0.45f) else c
        // far features rising above the ground line
        when (level.terrain) {
            Terrain.BEACH, Terrain.ISLAND -> {
                drawRect(Brush.verticalGradient(listOf(nt(Color(0xFF4FC3F7)), nt(Color(0xFF0277BD))), top - h * 0.06f, top), Offset(0f, top - h * 0.06f), Size(w, h * 0.06f + 1f))
                for (i in 0 until 12) drawLine(Color.White, Offset(frac(hash(i) + t * 0.02f) * w, top - h * 0.05f + hash(i, 2f) * h * 0.045f), Offset(frac(hash(i) + t * 0.02f) * w + w * 0.04f, top - h * 0.05f + hash(i, 2f) * h * 0.045f), 2f, alpha = 0.5f)
            }
            Terrain.MEADOW -> hills(this, top, w, h * 0.08f, nt(Color(0xFF9CCC65)), nt(Color(0xFF7CB342)), 3f)
            Terrain.DESERT -> hills(this, top, w, h * 0.07f, nt(Color(0xFFFFCC80)), nt(Color(0xFFE6A456)), 2.2f)
            Terrain.FOREST -> { hills(this, top, w, h * 0.06f, nt(Color(0xFF4E7D47)), nt(Color(0xFF2E5530)), 4f); for (i in 0 until 14) pine(this, w * (i / 13f), top + h * 0.005f, h * (0.05f + hash(i, 3f) * 0.03f), nt(Color(0xFF2E5E33)), false) }
            Terrain.LAKE -> mountains(this, top, w, h * 0.16f, nt(Color(0xFF8DA4C2)), nt(Color(0xFF5B7090)), true)
            Terrain.SNOW -> mountains(this, top, w, h * 0.2f, nt(Color(0xFFDCE8F5)), nt(Color(0xFF9DB3CF)), true)
            Terrain.CITY -> skyline(this, top, w, h, t)
            Terrain.TUNDRA -> hills(this, top, w, h * 0.05f, nt(Color(0xFFDDEBF7)), nt(Color(0xFFA9C1DD)), 2f)
            Terrain.CANYON -> mesas(this, top, w, h)
        }
        // ground body
        val (g1, g2) = when (level.terrain) {
            Terrain.BEACH -> Color(0xFFF7E3AE) to Color(0xFFE3B977)
            Terrain.ISLAND -> Color(0xFF29B6F6) to Color(0xFF01579B)
            Terrain.MEADOW -> Color(0xFF8BD16A) to Color(0xFF4C9A3C)
            Terrain.DESERT -> Color(0xFFF5C982) to Color(0xFFD08C45)
            Terrain.FOREST -> Color(0xFF6BA556) to Color(0xFF2F5E2A)
            Terrain.LAKE -> Color(0xFF8BCB6A) to Color(0xFF3F8A3A)
            Terrain.SNOW -> Color(0xFFF4F9FF) to Color(0xFFB7CBE3)
            Terrain.CITY -> Color(0xFF6B7385) to Color(0xFF3A404D)
            Terrain.TUNDRA -> Color(0xFFE3EEF9) to Color(0xFF9DB6D3)
            Terrain.CANYON -> Color(0xFFE08A5A) to Color(0xFF9E4626)
        }
        drawRect(Brush.verticalGradient(listOf(nt(g1), nt(g2)), top, h), Offset(0f, top), Size(w, h - top + 2f))
        // ground details
        when (level.terrain) {
            Terrain.BEACH -> {
                drawRect(Color.White, Offset(0f, top), Size(w, h * 0.006f), alpha = 0.7f)
                palm(this, w * 0.1f, landLine + h * 0.02f, h * 0.16f, 1f)
                palm(this, w * 0.9f, landLine + h * 0.03f, h * 0.14f, -1f)
            }
            Terrain.ISLAND -> {
                val iw = w * 0.42f
                drawOval(Color(0xFF80DEEA), Offset(targetX - iw * 1.12f, landLine - h * 0.06f), Size(iw * 2.24f, h * 0.15f), alpha = 0.6f)
                drawOval(Brush.verticalGradient(listOf(Color(0xFFFFF0C2), Color(0xFFE8C584)), landLine - h * 0.05f, landLine + h * 0.08f), Offset(targetX - iw, landLine - h * 0.05f), Size(iw * 2f, h * 0.13f))
                palm(this, targetX - iw * 0.78f, landLine + h * 0.01f, h * 0.15f, 1f)
                palm(this, targetX + iw * 0.8f, landLine + h * 0.02f, h * 0.13f, -1f)
            }
            Terrain.MEADOW -> { tree(this, w * 0.08f, landLine + h * 0.03f, h * 0.09f); tree(this, w * 0.92f, landLine + h * 0.05f, h * 0.1f); flowers(this, top, w, h) }
            Terrain.DESERT -> { cactus(this, w * 0.1f, landLine + h * 0.04f, h * 0.09f); cactus(this, w * 0.88f, landLine + h * 0.02f, h * 0.07f) }
            Terrain.FOREST -> { pine(this, w * 0.07f, landLine + h * 0.06f, h * 0.15f, Color(0xFF2E6B35), false); pine(this, w * 0.93f, landLine + h * 0.07f, h * 0.17f, Color(0xFF2E6B35), false) }
            Terrain.LAKE -> {
                drawOval(Brush.verticalGradient(listOf(Color(0xFF64B5F6), Color(0xFF1565C0)), top + h * 0.01f, top + h * 0.12f), Offset(if (targetX > w / 2) -w * 0.2f else w * 0.55f, top + h * 0.015f), Size(w * 0.65f, h * 0.1f))
                tree(this, if (targetX > w / 2) w * 0.9f else w * 0.1f, landLine + h * 0.05f, h * 0.09f)
            }
            Terrain.SNOW -> { pine(this, w * 0.08f, landLine + h * 0.05f, h * 0.14f, Color(0xFF2E6B4F), true); pine(this, w * 0.92f, landLine + h * 0.04f, h * 0.12f, Color(0xFF2E6B4F), true) }
            Terrain.CITY -> drawRect(Color(0xFF2B303B), Offset(0f, top), Size(w, h * 0.008f))
            Terrain.TUNDRA -> { for (i in 0 until 6) drawOval(Color(0xFF7F95B3), Offset(w * hash(i, 4f), top + h * (0.03f + hash(i, 5f) * 0.12f)), Size(w * 0.06f, h * 0.012f), alpha = 0.6f) }
            Terrain.CANYON -> { for (i in 0 until 5) drawOval(Color(0xFF8D3B1E), Offset(w * hash(i, 8f), top + h * (0.04f + hash(i, 9f) * 0.14f)), Size(w * 0.08f, h * 0.018f), alpha = 0.6f) }
        }
        // landing target
        val tr = level.targetRadius * w
        val tc = Offset(targetX, landLine)
        if (level.terrain == Terrain.CITY) {
            drawOval(Color(0xFF2E3440), Offset(tc.x - tr * 1.35f, tc.y - tr * 0.45f), Size(tr * 2.7f, tr * 0.9f))
            drawOval(Color(0xFFFFD54F), Offset(tc.x - tr, tc.y - tr * 0.33f), Size(tr * 2f, tr * 0.66f), style = Stroke(tr * 0.08f))
            drawLine(Color.White, Offset(tc.x - tr * 0.3f, tc.y - tr * 0.18f), Offset(tc.x - tr * 0.3f, tc.y + tr * 0.18f), tr * 0.09f)
            drawLine(Color.White, Offset(tc.x + tr * 0.3f, tc.y - tr * 0.18f), Offset(tc.x + tr * 0.3f, tc.y + tr * 0.18f), tr * 0.09f)
            drawLine(Color.White, Offset(tc.x - tr * 0.3f, tc.y), Offset(tc.x + tr * 0.3f, tc.y), tr * 0.09f)
            for (k in 0 until 6) {
                val a = k / 6f * 2f * PI.toFloat() + t
                val on = frac(t * 2f + k / 6f) < 0.5f
                drawCircle(if (on) Color(0xFF69F0AE) else Color(0xFF1B5E20), tr * 0.06f, Offset(tc.x + cos(a) * tr * 1.25f, tc.y + sin(a) * tr * 0.41f))
            }
        } else {
            val rings = arrayOf(Color(0xFFE53935), Color.White, Color(0xFFE53935), Color.White, Color(0xFFFFC107))
            drawOval(Color(0x33000000), Offset(tc.x - tr * 1.08f, tc.y - tr * 0.3f), Size(tr * 2.16f, tr * 0.72f))
            for ((i, col) in rings.withIndex()) {
                val k = 1f - i * 0.19f
                drawOval(col, Offset(tc.x - tr * k, tc.y - tr * 0.33f * k), Size(tr * 2f * k, tr * 0.66f * k))
            }
            // flag
            val fx = tc.x + tr * 1.25f
            drawLine(Color(0xFFECEFF1), Offset(fx, tc.y), Offset(fx, tc.y - tr * 1.1f), tr * 0.05f)
            path2.reset()
            val wave = sin(t * 6f) * tr * 0.06f
            path2.moveTo(fx, tc.y - tr * 1.1f); path2.lineTo(fx + tr * 0.55f, tc.y - tr * 0.95f + wave); path2.lineTo(fx, tc.y - tr * 0.8f); path2.close()
            drawPath(path2, Painter.Orange)
        }
        // diver's shadow helps aiming
        if (closeness > 0f) {
            val sw = w * 0.09f * (0.6f + closeness * 0.6f)
            drawOval(Color.Black, Offset(diverX - sw, landLine - sw * 0.22f), Size(sw * 2f, sw * 0.44f), alpha = 0.32f * closeness)
        }
    }

    private fun hills(ds: DrawScope, top: Float, w: Float, amp: Float, c1: Color, c2: Color, freq: Float) = with(ds) {
        path2.reset()
        path2.moveTo(0f, top + 2f)
        var x = 0f
        while (x <= w + 1f) {
            path2.lineTo(x, top - amp * (0.55f + 0.45f * sin(x / w * freq * PI.toFloat() + 0.7f)))
            x += w / 20f
        }
        path2.lineTo(w, top + 2f); path2.close()
        drawPath(path2, Brush.verticalGradient(listOf(c1, c2), top - amp, top))
    }

    private fun mountains(ds: DrawScope, top: Float, w: Float, amp: Float, c1: Color, c2: Color, snow: Boolean) = with(ds) {
        val peaks = floatArrayOf(-0.05f, 0.18f, 0.38f, 0.6f, 0.82f, 1.05f)
        val hs = floatArrayOf(0.6f, 1f, 0.7f, 0.9f, 0.65f, 0.8f)
        for (i in peaks.indices) {
            val px = peaks[i] * w; val ph = amp * hs[i]; val bw = w * 0.22f
            path2.reset()
            path2.moveTo(px - bw, top + 2f); path2.lineTo(px, top - ph); path2.lineTo(px + bw, top + 2f); path2.close()
            drawPath(path2, Brush.horizontalGradient(listOf(c1, c2), px - bw * 0.2f, px + bw * 0.5f))
            if (snow) {
                path2.reset()
                path2.moveTo(px, top - ph); path2.lineTo(px - bw * 0.3f, top - ph * 0.7f); path2.lineTo(px - bw * 0.1f, top - ph * 0.74f)
                path2.lineTo(px + bw * 0.05f, top - ph * 0.66f); path2.lineTo(px + bw * 0.3f, top - ph * 0.7f); path2.close()
                drawPath(path2, Color.White, alpha = 0.95f)
            }
        }
    }

    private fun mesas(ds: DrawScope, top: Float, w: Float, h: Float) = with(ds) {
        val xs = floatArrayOf(0.02f, 0.3f, 0.62f, 0.85f)
        val ws = floatArrayOf(0.2f, 0.14f, 0.18f, 0.16f)
        val hs = floatArrayOf(0.12f, 0.17f, 0.1f, 0.14f)
        for (i in xs.indices) {
            val x = xs[i] * w; val ww = ws[i] * w; val hh = hs[i] * h
            path2.reset()
            path2.moveTo(x - ww * 0.15f, top + 2f); path2.lineTo(x, top - hh); path2.lineTo(x + ww, top - hh); path2.lineTo(x + ww * 1.15f, top + 2f); path2.close()
            drawPath(path2, Brush.horizontalGradient(listOf(Color(0xFFE0894F), Color(0xFFB3532C), Color(0xFF7E3418)), x, x + ww))
            for (k in 1..3) drawLine(Color(0x33000000), Offset(x - ww * 0.05f * k, top - hh + hh * k / 4f), Offset(x + ww + ww * 0.05f * k, top - hh + hh * k / 4f), 2f)
        }
    }

    private fun skyline(ds: DrawScope, top: Float, w: Float, h: Float, t: Float) = with(ds) {
        for (i in 0 until 11) {
            val bw = w * (0.07f + hash(i, 2f) * 0.06f)
            val x = w * (i / 10.5f) - bw * 0.3f
            val bh = h * (0.08f + hash(i, 3f) * 0.18f)
            drawRect(Brush.horizontalGradient(listOf(Color(0xFF2A3350), Color(0xFF151B2E)), x, x + bw), Offset(x, top - bh), Size(bw, bh + 2f))
            val cols = 3; val rows = (bh / (h * 0.018f)).toInt()
            for (r in 0 until rows) for (c in 0 until cols) {
                val lit = hash(i * 31 + r * 7 + c, 1f) > 0.45f
                if (lit) drawRect(Color(0xFFFFE08A), Offset(x + bw * (0.15f + c * 0.27f), top - bh + h * 0.008f + r * h * 0.018f), Size(bw * 0.14f, h * 0.008f), alpha = 0.85f)
            }
            if (i % 4 == 1) drawCircle(Color(0xFFFF5252), w * 0.006f, Offset(x + bw / 2, top - bh - h * 0.004f), alpha = if (frac(t + i * 0.3f) < 0.5f) 1f else 0.2f)
        }
    }

    private fun palm(ds: DrawScope, x: Float, base: Float, hh: Float, lean: Float) = with(ds) {
        path2.reset()
        path2.moveTo(x, base)
        path2.quadraticTo(x + lean * hh * 0.25f, base - hh * 0.5f, x + lean * hh * 0.15f, base - hh)
        drawPath(path2, Color(0xFF8D6E63), style = Stroke(hh * 0.07f, cap = StrokeCap.Round))
        val tx = x + lean * hh * 0.15f; val ty = base - hh
        for (k in 0 until 6) {
            val a = -PI.toFloat() + k * PI.toFloat() / 5f
            path2.reset()
            path2.moveTo(tx, ty)
            path2.quadraticTo(tx + cos(a) * hh * 0.3f, ty - hh * 0.18f, tx + cos(a) * hh * 0.42f, ty + sin(a).coerceAtLeast(-0.3f) * hh * 0.1f + hh * 0.12f)
            drawPath(path2, if (k % 2 == 0) Color(0xFF43A047) else Color(0xFF2E7D32), style = Stroke(hh * 0.06f, cap = StrokeCap.Round))
        }
        drawCircle(Color(0xFF6D4C41), hh * 0.035f, Offset(tx - hh * 0.03f, ty + hh * 0.04f))
    }

    private fun tree(ds: DrawScope, x: Float, base: Float, hh: Float) = with(ds) {
        drawRect(Color(0xFF6D4C41), Offset(x - hh * 0.06f, base - hh * 0.45f), Size(hh * 0.12f, hh * 0.45f))
        val c = Offset(x, base - hh * 0.7f)
        drawCircle(Brush.radialGradient(listOf(Color(0xFF9CCC65), Color(0xFF558B2F), Color(0xFF33691E)), Offset(c.x - hh * 0.12f, c.y - hh * 0.15f), hh * 0.55f), hh * 0.38f, c)
    }

    private fun pine(ds: DrawScope, x: Float, base: Float, hh: Float, col: Color, snow: Boolean) = with(ds) {
        drawRect(Color(0xFF5D4037), Offset(x - hh * 0.04f, base - hh * 0.15f), Size(hh * 0.08f, hh * 0.15f))
        for (k in 0 until 3) {
            val ty = base - hh * (0.15f + k * 0.26f)
            val bw = hh * (0.32f - k * 0.07f)
            path2.reset()
            path2.moveTo(x - bw, ty); path2.lineTo(x, ty - hh * 0.38f); path2.lineTo(x + bw, ty); path2.close()
            drawPath(path2, Brush.horizontalGradient(listOf(lerp(col, Color.White, 0.15f), col, lerp(col, Color.Black, 0.3f)), x - bw, x + bw))
            if (snow) {
                path2.reset()
                path2.moveTo(x - bw * 0.35f, ty - hh * 0.25f); path2.lineTo(x, ty - hh * 0.38f); path2.lineTo(x + bw * 0.35f, ty - hh * 0.25f); path2.close()
                drawPath(path2, Color.White)
            }
        }
    }

    private fun cactus(ds: DrawScope, x: Float, base: Float, hh: Float) = with(ds) {
        val g = Brush.horizontalGradient(listOf(Color(0xFF81C784), Color(0xFF388E3C), Color(0xFF1B5E20)), x - hh * 0.1f, x + hh * 0.1f)
        drawRoundRect(g, Offset(x - hh * 0.09f, base - hh), Size(hh * 0.18f, hh), CornerRadius(hh * 0.09f))
        drawRoundRect(g, Offset(x - hh * 0.34f, base - hh * 0.7f), Size(hh * 0.13f, hh * 0.35f), CornerRadius(hh * 0.065f))
        drawRoundRect(g, Offset(x - hh * 0.34f, base - hh * 0.42f), Size(hh * 0.3f, hh * 0.11f), CornerRadius(hh * 0.055f))
        drawRoundRect(g, Offset(x + hh * 0.21f, base - hh * 0.8f), Size(hh * 0.13f, hh * 0.38f), CornerRadius(hh * 0.065f))
        drawRoundRect(g, Offset(x + hh * 0.04f, base - hh * 0.5f), Size(hh * 0.3f, hh * 0.11f), CornerRadius(hh * 0.055f))
    }

    private fun flowers(ds: DrawScope, top: Float, w: Float, h: Float) = with(ds) {
        for (i in 0 until 26) {
            val x = hash(i, 21f) * w; val y = top + h * (0.02f + hash(i, 22f) * 0.2f)
            val col = if (i % 3 == 0) Color(0xFFFFEB3B) else if (i % 3 == 1) Color(0xFFFF80AB) else Color.White
            drawCircle(col, w * 0.006f, Offset(x, y))
        }
    }
}
