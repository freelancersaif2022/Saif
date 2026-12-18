package com.nimbusforge.stratodive.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nimbusforge.stratodive.audio.SoundManager
import com.nimbusforge.stratodive.audio.Sfx
import com.nimbusforge.stratodive.data.Prefs
import com.nimbusforge.stratodive.game.GameEngine
import com.nimbusforge.stratodive.game.Levels
import com.nimbusforge.stratodive.game.Painter
import com.nimbusforge.stratodive.game.Phase
import com.nimbusforge.stratodive.game.Renderer
import kotlin.math.sin

@Composable
fun GameScreen(
    levelNumber: Int,
    prefs: Prefs,
    sound: SoundManager,
    appPaused: Boolean,
    onRestart: () -> Unit,
    onMenu: () -> Unit,
    onNext: (Int) -> Unit,
) {
    val level = remember(levelNumber) { Levels.all[levelNumber - 1] }
    val engine = remember(levelNumber) { GameEngine(level) { sound.play(it) } }
    val renderer = remember { Renderer() }
    val painter = remember { Painter() }
    val frame = remember { mutableIntStateOf(0) }

    // game loop
    LaunchedEffect(engine) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else (now - last) / 1_000_000_000f
                last = now
                engine.update(dt)
                frame.intValue++
            }
        }
    }
    // wind ambience follows the phase
    LaunchedEffect(engine.phase, engine.paused) {
        when {
            engine.paused -> sound.stopWind()
            engine.phase == Phase.FREEFALL -> sound.startWind(0.4f)
            engine.phase == Phase.CANOPY -> sound.startWind(0.15f)
            else -> sound.stopWind()
        }
    }
    LaunchedEffect(appPaused) { if (appPaused && (engine.phase == Phase.FREEFALL || engine.phase == Phase.CANOPY)) engine.paused = true }
    LaunchedEffect(engine.result) { engine.result?.let { prefs.saveResult(level.number, it.stars, it.score) } }
    DisposableEffect(Unit) { onDispose { sound.stopWind() } }

    BackHandler {
        when {
            engine.result != null || engine.gameOver || engine.phase == Phase.READY -> onMenu()
            else -> engine.paused = !engine.paused
        }
    }

    GameView(engine, prefs, renderer, painter, { frame.intValue }, onRestart, onMenu, onNext)
}

/** Stateless game view: canvas, HUD and popups. Also used to render store screenshots. */
@Composable
fun GameView(
    engine: GameEngine,
    prefs: Prefs?,
    renderer: Renderer,
    painter: Painter,
    frameTick: () -> Int,
    onRestart: () -> Unit,
    onMenu: () -> Unit,
    onNext: (Int) -> Unit,
) {
    val level = engine.level
    Box(Modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { engine.resize(it.width.toFloat(), it.height.toFloat()) }
                .pointerInput(engine) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull() ?: break
                            if (ch.pressed) engine.drag(ch.positionChange().x)
                        } while (ev.changes.any { it.pressed })
                    }
                }
        ) {
            frameTick() // read to redraw every frame
            renderer.draw(this, engine)
        }

        if (engine.phase != Phase.READY) Hud(engine, painter, level.name) { engine.paused = true }

        // banner text
        val banner = engine.banner
        AnimatedVisibility(banner.isNotEmpty(), Modifier.align(Alignment.Center).padding(bottom = 160.dp), enter = scaleIn() + fadeIn(), exit = fadeOut()) {
            Title3D(banner.ifEmpty { " " }, 30.sp)
        }

        // parachute pull button
        AnimatedVisibility(engine.showPull, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 40.dp), enter = scaleIn(), exit = scaleOut() + fadeOut()) {
            val pulse = 1f + sin(engine.time * 10f) * 0.06f
            Box(
                Modifier
                    .scale(pulse)
                    .size(124.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFFFFB46B), Palette.Orange, Palette.OrangeDeep)))
                    .border(4.dp, Color.White, CircleShape)
                    .clickable(remember { MutableInteractionSource() }, null) { engine.pull() },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Label("PULL!", 28.sp, weight = FontWeight.Black)
                    Label("parachute", 12.sp, weight = FontWeight.Bold)
                }
            }
        }

        // ---------- popups ----------
        if (engine.phase == Phase.READY) {
            Popup {
                Label("LEVEL ${level.number}", 16.sp, color = Color(0xFFFFD27A), weight = FontWeight.ExtraBold)
                Title3D(level.name.uppercase(), 32.sp)
                Spacer(Modifier.height(12.dp))
                InfoRow("Jump altitude", fmtMeters(level.startAlt))
                InfoRow("Landing zone", level.place)
                InfoRow("Wind", when { level.wind < 0.04f -> "Calm"; level.wind < 0.07f -> "Breezy"; else -> "Strong" })
                Spacer(Modifier.height(12.dp))
                Label("Drag left and right to steer. Grab stars and fly through golden rings. Avoid hazards, hit PULL! at 1,500 m and land on the target.", 14.sp, color = Color(0xDDFFFFFF), weight = FontWeight.Medium)
                Spacer(Modifier.height(18.dp))
                GameButton("START JUMP", { engine.start() }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                GameButton("MENU", onMenu, Modifier.fillMaxWidth(), top = Color(0xFF4659A8), bottom = Color(0xFF22306B), height = 48.dp, fontSize = 17.sp)
            }
        }
        if (engine.paused && engine.result == null && !engine.gameOver) {
            Popup {
                Title3D("PAUSED", 36.sp)
                Spacer(Modifier.height(6.dp))
                Label("${level.name}  ·  ${fmtMeters(engine.hudAlt)}", 14.sp, color = Color(0xDDFFFFFF))
                Spacer(Modifier.height(20.dp))
                GameButton("RESUME", { engine.paused = false }, Modifier.fillMaxWidth(), top = Palette.Teal, bottom = Palette.TealDeep)
                Spacer(Modifier.height(12.dp))
                GameButton("RESTART", onRestart, Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                GameButton("MENU", onMenu, Modifier.fillMaxWidth(), top = Color(0xFF4659A8), bottom = Color(0xFF22306B), height = 50.dp, fontSize = 18.sp)
            }
        }
        if (engine.gameOver) {
            Popup {
                Title3D("OUCH!", 40.sp)
                Spacer(Modifier.height(4.dp))
                Label("You ran out of lives at ${fmtMeters(engine.hudAlt)}", 15.sp, color = Color(0xDDFFFFFF))
                Spacer(Modifier.height(6.dp))
                Label("Score  ${engine.hudScore}", 20.sp, color = Palette.Gold, weight = FontWeight.Black)
                Spacer(Modifier.height(20.dp))
                GameButton("RESTART", onRestart, Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                GameButton("MENU", onMenu, Modifier.fillMaxWidth(), top = Color(0xFF4659A8), bottom = Color(0xFF22306B), height = 50.dp, fontSize = 18.sp)
            }
        }
        engine.result?.let { r ->
            Popup {
                Title3D(if (level.number == 10) "LEGEND!" else "TOUCHDOWN!", 34.sp)
                Spacer(Modifier.height(10.dp))
                val anim = remember { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(Unit) { anim.animateTo(1f, tween(900)) }
                val appear = anim.value
                Canvas(Modifier.size(200.dp, 64.dp)) {
                    for (i in 0 until 3) {
                        val big = if (i == 1) 1.2f else 1f
                        val s = ((appear * 3f - i).coerceIn(0f, 1f))
                        painter.drawStar(this, Offset(size.width * (0.18f + i * 0.32f), size.height * (if (i == 1) 0.45f else 0.58f)), size.height * 0.4f * big * (0.4f + 0.6f * s), i < r.stars && s > 0.5f)
                    }
                }
                Spacer(Modifier.height(8.dp))
                InfoRow(r.landingLabel, "+${r.landingBonus}")
                InfoRow("Stars x${r.starsCollected}  ·  Rings x${r.rings}", "+${r.starsCollected * 50 + r.rings * 150}")
                InfoRow("Parachute pull", "+${r.pullBonus}")
                if (r.livesLeft == 3) InfoRow("No damage", "+500")
                Spacer(Modifier.height(8.dp))
                Label("SCORE  ${r.score}", 26.sp, color = Palette.Gold, weight = FontWeight.Black)
                Spacer(Modifier.height(18.dp))
                if (level.number < 10) {
                    GameButton("NEXT JUMP", { onNext(level.number + 1) }, Modifier.fillMaxWidth(), top = Palette.Teal, bottom = Palette.TealDeep)
                } else {
                    Label("You conquered every jump from the edge of space!", 14.sp, color = Color(0xDDFFFFFF))
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GameButton("REPLAY", onRestart, Modifier.weight(1f), height = 52.dp, fontSize = 18.sp)
                    GameButton("MENU", onMenu, Modifier.weight(1f), top = Color(0xFF4659A8), bottom = Color(0xFF22306B), height = 52.dp, fontSize = 18.sp)
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Label(label, 15.sp, Modifier.weight(1f), color = Color(0xDDFFFFFF), weight = FontWeight.SemiBold, align = androidx.compose.ui.text.style.TextAlign.Start)
        Label(value, 15.sp, color = Color.White, weight = FontWeight.ExtraBold)
    }
}

@Composable
private fun Hud(engine: GameEngine, painter: Painter, name: String, onPause: () -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column {
                Canvas(Modifier.size(96.dp, 28.dp)) {
                    for (i in 0 until 3) painter.drawHeart(this, Offset(size.height * 0.55f + i * size.height * 1.15f, size.height * 0.5f), size.height * 0.42f, i < engine.hudLives)
                }
                Spacer(Modifier.height(4.dp))
                Label(name, 12.sp, color = Color(0xCCFFFFFF), weight = FontWeight.SemiBold)
            }
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(Color(0x77000000)).border(1.5.dp, Color(0x55FFFFFF), RoundedCornerShape(16.dp)).padding(horizontal = 14.dp, vertical = 4.dp)
                ) { Label(fmtMeters(engine.hudAlt), 22.sp, weight = FontWeight.Black) }
                Label("SCORE ${engine.hudScore}", 14.sp, color = Palette.Gold, weight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.weight(1f))
            RoundButton(onPause, size = 48.dp) { pauseIcon() }
        }
        // altitude progress rail
        Box(Modifier.align(Alignment.CenterStart).width(10.dp).fillMaxHeight(0.45f).clip(RoundedCornerShape(5.dp)).background(Color(0x55000000))) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(engine.progress.coerceIn(0.02f, 1f)).clip(RoundedCornerShape(5.dp)).background(Brush.verticalGradient(listOf(Palette.Sky, Palette.Orange))))
        }
        if (engine.shieldLeft > 0f) {
            Label("SHIELD ${engine.shieldLeft.toInt() + 1}s", 13.sp, Modifier.align(Alignment.TopCenter).padding(top = 78.dp), color = Color(0xFF9AF0FF), weight = FontWeight.ExtraBold)
        }
    }
}
