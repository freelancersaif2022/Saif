package com.nimbusforge.stratodive.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.sin

/** Composes a full game frame from the engine state. */
class Renderer(private val p: Painter = Painter()) {

    fun draw(ds: DrawScope, e: GameEngine) = with(ds) {
        val w = size.width; val h = size.height
        val t = e.time
        val sx = if (e.shake > 0f) sin(t * 90f) * w * 0.012f * (e.shake / 0.45f) else 0f
        val sy = if (e.shake > 0f) sin(t * 77f + 1f) * w * 0.01f * (e.shake / 0.45f) else 0f
        translate(sx, sy) {
            p.drawSky(this, e.alt, e.level, t)
            p.drawEarth(this, e.alt, e.level, t)

            val cloudA = (1f - (e.alt - 9000f) / 8000f).coerceIn(0f, 0.92f) * (if (e.level.night) 0.55f else 1f)
            for (i in 0 until e.cN) if (e.cD[i] < 0.9f) p.drawCloud(this, e.cX[i], e.cY[i], w * 0.16f * e.cS[i] * (0.6f + e.cD[i]), cloudA * (0.45f + e.cD[i] * 0.5f))

            if (e.phase == Phase.FREEFALL || e.phase == Phase.CRASHED) {
                for (i in 0 until e.sN) {
                    drawLine(Color.White, Offset(e.sX[i], e.sY[i]), Offset(e.sX[i], e.sY[i] + e.sL[i] * h), w * 0.004f, StrokeCap.Round, alpha = 0.22f)
                }
            }

            if (e.landLine < h * 1.35f) {
                val closeness = (1f - (e.landLine - (e.py + w * 0.105f)) / (h * 0.6f)).coerceIn(0f, 1f)
                p.drawTerrain(this, e.level, e.landLine, e.landingX, t, e.px, if (e.phase == Phase.LANDED) 1f else closeness)
            }

            for (c in e.items) if (c.alive) p.drawItem(this, c, t)
            for (o in e.obstacles) if (o.alive) p.drawObstacle(this, o, t, w)

            val blink = e.invuln > 0f && e.phase != Phase.CRASHED && ((t * 12f).toInt() % 2 == 0)
            val diverScale = w * 0.11f
            if (!blink) {
                val tilt = if (e.phase == Phase.CRASHED) e.crashSpin else e.tilt + (if (e.canopy > 0.5f) sin(t * 1.8f) * 4f else 0f)
                p.drawDiver(this, e.px, e.py, diverScale, tilt, e.flap, e.canopy)
            }
            if (e.shieldLeft > 0f) {
                val pulse = 1f + sin(t * 6f) * 0.04f
                val r = w * 0.13f * pulse
                val c = Offset(e.px, e.py)
                val a = if (e.shieldLeft < 1.5f && (t * 8f).toInt() % 2 == 0) 0.35f else 1f
                drawCircle(Brush.radialGradient(listOf(Color(0x0054D8FF), Color(0x3354D8FF), Color(0x9954D8FF)), c, r), r, c, alpha = a)
                drawCircle(Color(0xFFB3F0FF), r, c, style = Stroke(w * 0.006f), alpha = a)
            }
            for (i in 0 until e.pN) {
                if (e.pLife[i] <= 0f) continue
                val a = (e.pLife[i] / e.pMax[i]).coerceIn(0f, 1f)
                drawCircle(Color(e.pColor[i]), e.pSize[i] * (0.5f + a * 0.5f), Offset(e.pX[i], e.pY[i]), alpha = a)
            }
            val frontA = cloudA * 0.3f * (if (e.landLine < h * 1.6f) 0f else 1f)
            if (frontA > 0.01f) for (i in 0 until e.cN) if (e.cD[i] >= 0.9f && kotlin.math.abs(e.cY[i] - e.py) > w * 0.2f) p.drawCloud(this, e.cX[i], e.cY[i], w * 0.24f * e.cS[i], frontA)
        }
        if (e.flash > 0f) drawRect(Color(0xFFFF2D2D), alpha = e.flash * 0.28f)
    }
}
