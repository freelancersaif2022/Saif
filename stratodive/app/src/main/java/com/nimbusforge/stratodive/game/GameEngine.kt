package com.nimbusforge.stratodive.game

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.nimbusforge.stratodive.audio.Sfx
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class Phase { READY, FREEFALL, CANOPY, LANDED, CRASHED }

enum class ColType { STAR, RING, SHIELD, HEART }

class Obstacle {
    var type = ObType.BIRDS
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    var r = 0f; var hitR = 0f; var k = 1f
    var rot = 0f; var rotSpeed = 0f
    var warn = 0f; var seed = 0f; var alive = false
}

class Collectible {
    var type = ColType.STAR
    var x = 0f; var y = 0f; var r = 0f; var seed = 0f; var alive = false
}

data class LevelResult(
    val stars: Int, val score: Int, val starsCollected: Int, val rings: Int,
    val landingLabel: String, val landingBonus: Int, val pullBonus: Int, val livesLeft: Int
)

/** All gameplay simulation. Coordinates are screen pixels; the world scrolls upward while the diver descends. */
class GameEngine(val level: Level, private val sound: (Sfx) -> Unit) {
    var w = 1f; var h = 1f
    private val rnd = Random(level.number * 7919 + System.nanoTime().toInt())

    // ---- observable HUD state ----
    var phase by mutableStateOf(Phase.READY); private set
    var hudAlt by mutableIntStateOf(level.startAlt); private set
    var hudScore by mutableIntStateOf(0); private set
    var hudLives by mutableIntStateOf(3); private set
    var showPull by mutableStateOf(false); private set
    var banner by mutableStateOf(""); private set
    var shieldLeft by mutableFloatStateOf(0f); private set
    var result by mutableStateOf<LevelResult?>(null); private set
    var gameOver by mutableStateOf(false); private set
    var paused by mutableStateOf(false)

    // ---- simulation state ----
    var time = 0f; private set
    var alt = level.startAlt.toFloat(); private set
    var px = 0.5f; var py = 0.3f
    var targetX = 0.5f
    var tilt = 0f; private set
    var flap = 0f; private set
    var canopy = 0f; private set
    var invuln = 0f; private set
    var shake = 0f; private set
    var scroll = 0f; private set
    var landLine = 1e6f; private set
    var landingX = 0.5f; private set
    var crashSpin = 0f; private set
    var gust = 0f; private set
    var flash = 0f; private set
    private var deployAlt = Levels.DEPLOY_ALT.toFloat()
    private var pullTimer = 0f
    private var pullBonus = 0
    private var obTimer = 1.2f
    private var colTimer = 0.6f
    private var endTimer = 0f
    private var score = 0f
    private var starsGot = 0
    private var ringsGot = 0
    private var bannerTimer = 0f
    private var sized = false

    val obstacles = Array(24) { Obstacle() }
    val items = Array(32) { Collectible() }

    // particles (struct of arrays, no allocation per frame)
    val pN = 160
    val pX = FloatArray(pN); val pY = FloatArray(pN); val pVx = FloatArray(pN); val pVy = FloatArray(pN)
    val pLife = FloatArray(pN); val pMax = FloatArray(pN); val pSize = FloatArray(pN); val pColor = LongArray(pN)

    // ambient layers
    val cN = 9
    val cX = FloatArray(cN); val cY = FloatArray(cN); val cS = FloatArray(cN); val cD = FloatArray(cN)
    val sN = 22
    val sX = FloatArray(sN); val sY = FloatArray(sN); val sL = FloatArray(sN)

    val freefallRate get() = (level.startAlt - Levels.DEPLOY_ALT) / level.freefallSeconds
    val progress get() = 1f - (alt / level.startAlt).coerceIn(0f, 1f)

    fun resize(width: Float, height: Float) {
        if (width <= 0f || height <= 0f) return
        val first = !sized
        w = width; h = height; sized = true
        if (first) {
            px = w * 0.5f; targetX = px; py = h * 0.32f
            for (i in 0 until cN) { cX[i] = rnd.nextFloat() * w; cY[i] = rnd.nextFloat() * h * 1.4f; cS[i] = 0.6f + rnd.nextFloat() * 0.9f; cD[i] = 0.25f + rnd.nextFloat() * 0.75f }
            for (i in 0 until sN) { sX[i] = rnd.nextFloat() * w; sY[i] = rnd.nextFloat() * h; sL[i] = 0.04f + rnd.nextFloat() * 0.1f }
        }
    }

    fun start() {
        if (phase != Phase.READY) return
        phase = Phase.FREEFALL
        showBanner("JUMP!")
    }

    fun drag(dx: Float) {
        if (phase == Phase.FREEFALL || phase == Phase.CANOPY) {
            targetX = (targetX + dx * 1.25f).coerceIn(w * 0.07f, w * 0.93f)
        }
    }

    fun pull() {
        if (phase != Phase.FREEFALL || !showPull) return
        pullBonus = if (pullTimer < 1.2f) 300 else 150
        showBanner(if (pullBonus == 300) "PERFECT PULL! +300" else "NICE PULL +150")
        deploy()
    }

    private fun deploy() {
        showPull = false
        phase = Phase.CANOPY
        deployAlt = max(alt, 300f)
        landingX = w * (0.28f + rnd.nextFloat() * 0.44f)
        score += pullBonus
        sound(Sfx.CHUTE)
        burst(px, py - w * 0.12f, 14, 0xFFFFFFFF, 0.6f)
    }

    private fun showBanner(text: String) { banner = text; bannerTimer = 1.6f }

    fun update(dtRaw: Float) {
        if (!sized || paused) return
        val dt = min(dtRaw, 0.05f)
        time += dt
        flap += dt
        if (bannerTimer > 0f) { bannerTimer -= dt; if (bannerTimer <= 0f) banner = "" }
        if (shake > 0f) shake = max(0f, shake - dt)
        if (flash > 0f) flash = max(0f, flash - dt * 2.5f)
        gust = sin(time * 0.45f) * 0.7f + sin(time * 1.3f + 1f) * 0.3f

        when (phase) {
            Phase.READY -> { scroll = h * 0.12f; ambient(dt); updateParticles(dt) }
            Phase.FREEFALL -> updateFreefall(dt)
            Phase.CANOPY -> updateCanopy(dt)
            Phase.LANDED -> {
                scroll = 0f; updateParticles(dt)
                endTimer -= dt
                if (endTimer <= 0f && result == null) finishLevel()
            }
            Phase.CRASHED -> {
                scroll = h * 0.2f
                crashSpin += dt * 540f
                py += h * 0.9f * dt
                moveEntities(dt); ambient(dt); updateParticles(dt)
                endTimer -= dt
                if (endTimer <= 0f && !gameOver) gameOver = true
            }
        }
        if (invuln > 0f) invuln = max(0f, invuln - dt)
        if (shieldLeft > 0f) shieldLeft = max(0f, shieldLeft - dt)
        hudScore = score.toInt()
        hudAlt = max(0, (alt / 10f).toInt() * 10)
    }

    private fun steer(dt: Float, response: Float, windMul: Float) {
        val wind = level.wind * w * (0.55f + 0.45f * gust) * windMul
        targetX = (targetX + wind * dt).coerceIn(w * 0.07f, w * 0.93f)
        val old = px
        px += (targetX - px) * min(1f, dt * response)
        val vel = (px - old) / max(dt, 0.001f)
        tilt += ((vel / w) * 22f - tilt) * min(1f, dt * 8f)
        tilt = tilt.coerceIn(-28f, 28f)
    }

    private fun updateFreefall(dt: Float) {
        if (alt > Levels.DEPLOY_ALT) {
            alt -= freefallRate * dt
            score += freefallRate * dt / 10f
        } else {
            // deploy window
            showPull = true
            pullTimer += dt
            alt -= 220f * dt
            if (alt <= 900f) { pullBonus = 0; showBanner("AUTO DEPLOY"); deploy(); return }
        }
        scroll = h * (0.62f + level.number * 0.035f)
        py += (h * 0.32f - py) * min(1f, dt * 3f)
        steer(dt, 9f, 1f)

        obTimer -= dt
        if (obTimer <= 0f && alt > Levels.DEPLOY_ALT + 300) {
            spawnObstacle()
            obTimer = level.obstacleEvery * (0.75f + rnd.nextFloat() * 0.5f)
        }
        colTimer -= dt
        if (colTimer <= 0f && alt > Levels.DEPLOY_ALT + 200) {
            spawnCollectibles()
            colTimer = 0.9f + rnd.nextFloat() * 0.7f
        }
        moveEntities(dt)
        collide()
        ambient(dt)
        updateParticles(dt)
    }

    private fun updateCanopy(dt: Float) {
        canopy = min(1f, canopy + dt * 2.2f)
        val canopySeconds = 9f
        alt -= deployAlt / canopySeconds * dt
        val prog = 1f - (alt / deployAlt).coerceIn(0f, 1f)
        py += (h * (0.36f + 0.26f * prog) - py) * min(1f, dt * 2f)
        val feet = py + w * 0.105f
        val travel = h * 1.05f
        scroll = travel / canopySeconds
        landLine = feet + (alt / deployAlt).coerceIn(0f, 1f) * travel
        steer(dt, 3.2f, 1.6f)

        obTimer -= dt
        if (obTimer <= 0f && alt > deployAlt * 0.45f) {
            spawnObstacle(ObType.BIRDS)
            obTimer = 2.6f + rnd.nextFloat()
        }
        colTimer -= dt
        if (colTimer <= 0f && alt > deployAlt * 0.35f) {
            spawnItem(ColType.STAR, w * (0.15f + rnd.nextFloat() * 0.7f), h * 1.08f)
            colTimer = 1.2f
        }
        moveEntities(dt)
        collide()
        ambient(dt)
        updateParticles(dt)

        if (alt <= 0f) {
            alt = 0f
            land(feet)
        }
    }

    private var landingLabel = ""
    private var landingBonus = 0

    private fun land(feet: Float) {
        phase = Phase.LANDED
        landLine = feet
        val d = abs(px - landingX) / w
        val tr = level.targetRadius
        when {
            d < tr * 0.35f -> { landingLabel = "PERFECT LANDING"; landingBonus = 1000 }
            d < tr -> { landingLabel = "GREAT LANDING"; landingBonus = 500 }
            d < tr * 2.4f -> { landingLabel = "SAFE LANDING"; landingBonus = 200 }
            else -> { landingLabel = "OFF TARGET"; landingBonus = 0 }
        }
        score += landingBonus
        showBanner(landingLabel)
        sound(Sfx.LAND)
        burst(px, feet, 22, 0xFFE8D9B5, 0.8f)
        endTimer = 1.4f
    }

    private fun finishLevel() {
        var stars = 1
        if (hudLives >= 2) stars++
        if (landingBonus >= 500) stars++
        if (hudLives == 3) score += 500
        result = LevelResult(stars, score.toInt(), starsGot, ringsGot, landingLabel, landingBonus, pullBonus, hudLives)
        hudScore = score.toInt()
        sound(Sfx.WIN)
    }

    // ---------------- spawning ----------------
    private fun freeOb(): Obstacle? = obstacles.firstOrNull { !it.alive }
    private fun freeItem(): Collectible? = items.firstOrNull { !it.alive }

    private fun spawnObstacle(forced: ObType? = null) {
        val types = Levels.obstaclesAt(alt, level)
        val t = forced ?: types[rnd.nextInt(types.size)]
        val o = freeOb() ?: return
        o.alive = true; o.type = t; o.warn = 0f; o.rot = 0f; o.rotSpeed = 0f; o.seed = rnd.nextFloat() * 100f
        o.x = w * (0.1f + rnd.nextFloat() * 0.8f); o.y = h + w * 0.25f; o.vx = 0f; o.vy = 0f; o.k = 1f
        when (t) {
            ObType.METEOR -> { o.r = w * (0.045f + rnd.nextFloat() * 0.03f); o.hitR = o.r * 0.8f; o.k = 1.35f; o.vx = (rnd.nextFloat() - 0.5f) * w * 0.35f; o.rotSpeed = 90f + rnd.nextFloat() * 120f }
            ObType.SATELLITE -> { o.r = w * 0.075f; o.hitR = o.r * 0.6f; o.k = 0.9f; o.vx = (rnd.nextFloat() - 0.5f) * w * 0.15f; o.rotSpeed = 25f + rnd.nextFloat() * 30f }
            ObType.BALLOON -> { o.r = w * 0.07f; o.hitR = o.r * 0.85f; o.k = 1f }
            ObType.JET -> {
                val left = rnd.nextBoolean()
                o.r = w * 0.16f; o.hitR = w * 0.06f; o.k = 0.25f
                o.x = if (left) -w * 0.25f else w * 1.25f
                o.y = h * (0.45f + rnd.nextFloat() * 0.35f)
                o.vx = if (left) w * 0.75f else -w * 0.75f
                o.warn = 1.1f
            }
            ObType.STORM -> { o.r = w * 0.17f; o.hitR = w * 0.1f; o.k = 0.85f; o.vx = (rnd.nextFloat() - 0.5f) * w * 0.06f }
            ObType.BIRDS -> {
                val left = rnd.nextBoolean()
                o.r = w * 0.06f; o.hitR = w * 0.055f; o.k = 0.8f
                o.x = if (left) -w * 0.1f else w * 1.1f
                o.y = h * (0.7f + rnd.nextFloat() * 0.4f)
                o.vx = (if (left) 1f else -1f) * w * (0.18f + rnd.nextFloat() * 0.12f)
            }
            ObType.HOT_AIR -> { o.r = w * 0.09f; o.hitR = o.r * 0.85f; o.k = 1f; o.vx = (rnd.nextFloat() - 0.5f) * w * 0.05f }
            ObType.DRONE -> { o.r = w * 0.05f; o.hitR = o.r * 0.9f; o.k = 0.9f }
        }
    }

    private fun spawnItem(t: ColType, x: Float, y: Float) {
        val c = freeItem() ?: return
        c.alive = true; c.type = t; c.x = x; c.y = y; c.seed = rnd.nextFloat() * 10f
        c.r = when (t) { ColType.RING -> w * 0.085f; ColType.STAR -> w * 0.035f; else -> w * 0.045f }
    }

    private fun spawnCollectibles() {
        val x = w * (0.14f + rnd.nextFloat() * 0.72f)
        val roll = rnd.nextFloat()
        when {
            roll < 0.04f && hudLives < 3 -> spawnItem(ColType.HEART, x, h + w * 0.1f)
            roll < 0.10f -> spawnItem(ColType.SHIELD, x, h + w * 0.1f)
            roll < 0.32f -> spawnItem(ColType.RING, x, h + w * 0.12f)
            roll < 0.62f -> {
                val dx = (rnd.nextFloat() - 0.5f) * w * 0.1f
                for (i in 0 until 4) spawnItem(ColType.STAR, (x + dx * i).coerceIn(w * 0.1f, w * 0.9f), h + w * 0.08f + i * w * 0.12f)
            }
            else -> spawnItem(ColType.STAR, x, h + w * 0.08f)
        }
    }

    // ---------------- movement & collision ----------------
    private fun moveEntities(dt: Float) {
        for (o in obstacles) {
            if (!o.alive) continue
            if (o.warn > 0f) { o.warn -= dt; continue }
            if (o.type == ObType.DRONE) o.vx += ((px - o.x) * 0.6f - o.vx) * min(1f, dt * 1.5f)
            if (o.type == ObType.BALLOON || o.type == ObType.HOT_AIR) o.vx = sin(time * 0.9f + o.seed) * w * 0.04f
            o.x += o.vx * dt
            o.y += (o.vy - scroll * o.k) * dt
            o.rot += o.rotSpeed * dt
            if (o.y < -w * 0.4f || o.x < -w * 0.5f || o.x > w * 1.5f) o.alive = false
        }
        for (c in items) {
            if (!c.alive) continue
            c.y -= scroll * dt
            if (c.y < -w * 0.2f) c.alive = false
        }
    }

    private fun collide() {
        val pr = w * 0.05f
        for (c in items) {
            if (!c.alive) continue
            val dx = c.x - px; val dy = c.y - py
            when (c.type) {
                ColType.RING -> if (abs(dy) < c.r * 0.35f && abs(dx) < c.r * 0.75f) {
                    c.alive = false; ringsGot++; score += 150; sound(Sfx.RING)
                    burst(c.x, c.y, 16, 0xFFFFD54A, 0.7f); showBanner("RING +150")
                }
                else -> if (hypot(dx, dy) < pr + c.r) {
                    c.alive = false
                    when (c.type) {
                        ColType.STAR -> { starsGot++; score += 50; sound(Sfx.STAR); burst(c.x, c.y, 8, 0xFFFFE27A, 0.5f) }
                        ColType.SHIELD -> { shieldLeft = 7f; sound(Sfx.SHIELD); burst(c.x, c.y, 14, 0xFF7FE8FF, 0.6f); showBanner("SHIELD!") }
                        ColType.HEART -> { hudLives = min(3, hudLives + 1); sound(Sfx.SHIELD); burst(c.x, c.y, 12, 0xFFFF6B8A, 0.6f); showBanner("+1 LIFE") }
                        else -> {}
                    }
                }
            }
        }
        if (invuln > 0f) return
        for (o in obstacles) {
            if (!o.alive || o.warn > 0f) continue
            val oy = if (o.type == ObType.HOT_AIR) o.y - o.r * 0.2f else o.y
            if (hypot(o.x - px, oy - py) < pr + o.hitR) {
                if (shieldLeft > 0f) {
                    shieldLeft = 0f; invuln = 0.8f
                    if (o.type != ObType.STORM && o.type != ObType.JET) o.alive = false
                    sound(Sfx.SHIELD); burst(o.x, o.y, 16, 0xFF9AF0FF, 0.7f); showBanner("BLOCKED!")
                    return
                }
                hit(o)
                return
            }
        }
    }

    private fun hit(o: Obstacle) {
        hudLives -= 1
        invuln = 1.7f; shake = 0.45f; flash = 1f
        if (o.type != ObType.STORM && o.type != ObType.JET) o.alive = false
        sound(Sfx.HIT)
        burst(px, py, 18, 0xFFFFA040, 0.7f)
        if (hudLives <= 0) {
            hudLives = 0
            phase = Phase.CRASHED
            showPull = false
            endTimer = 1.5f
            sound(Sfx.LOSE)
        }
    }

    private fun ambient(dt: Float) {
        for (i in 0 until cN) {
            cY[i] -= scroll * (0.35f + cD[i] * 0.9f) * dt
            if (cY[i] < -h * 0.25f) { cY[i] = h * (1.1f + rnd.nextFloat() * 0.4f); cX[i] = rnd.nextFloat() * w; cS[i] = 0.6f + rnd.nextFloat() * 0.9f }
        }
        for (i in 0 until sN) {
            sY[i] -= scroll * 2.4f * dt
            if (sY[i] < -h * 0.15f) { sY[i] = h * (1f + rnd.nextFloat() * 0.3f); sX[i] = rnd.nextFloat() * w }
        }
    }

    // ---------------- particles ----------------
    fun burst(x: Float, y: Float, n: Int, color: Long, life: Float) {
        var made = 0
        for (i in 0 until pN) {
            if (pLife[i] > 0f) continue
            val a = rnd.nextFloat() * 6.2832f
            val sp = w * (0.15f + rnd.nextFloat() * 0.45f)
            pX[i] = x; pY[i] = y
            pVx[i] = kotlin.math.cos(a) * sp; pVy[i] = sin(a) * sp
            pLife[i] = life * (0.6f + rnd.nextFloat() * 0.6f); pMax[i] = pLife[i]
            pSize[i] = w * (0.008f + rnd.nextFloat() * 0.012f)
            pColor[i] = color
            if (++made >= n) break
        }
    }

    private fun updateParticles(dt: Float) {
        for (i in 0 until pN) {
            if (pLife[i] <= 0f) continue
            pLife[i] -= dt
            pX[i] += pVx[i] * dt; pY[i] += pVy[i] * dt - scroll * 0.3f * dt
            pVx[i] *= (1f - dt * 2.5f); pVy[i] *= (1f - dt * 2.5f)
        }
    }
}
