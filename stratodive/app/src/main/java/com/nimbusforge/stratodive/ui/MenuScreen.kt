package com.nimbusforge.stratodive.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nimbusforge.stratodive.audio.SoundManager
import com.nimbusforge.stratodive.data.Prefs
import com.nimbusforge.stratodive.game.Collectible
import com.nimbusforge.stratodive.game.ColType
import com.nimbusforge.stratodive.game.Levels
import com.nimbusforge.stratodive.game.Painter
import kotlin.math.min
import kotlin.math.sin

/** Animated sky scene used behind the menu screens. */
@Composable
fun MenuBackground(showDiver: Boolean = true) {
    val clock = rememberClock()
    val painter = remember { Painter() }
    val level = remember { Levels.all[9] }
    val item = remember { Collectible() }
    Canvas(Modifier.fillMaxSize()) {
        val t = clock.value
        val w = size.width; val h = size.height
        val alt = 27000f + sin(t * 0.15f) * 2500f
        painter.drawSky(this, alt, level, t)
        painter.drawEarth(this, alt, level, t)
        for (i in 0 until 6) {
            val sp = 0.015f + Painter.hash(i, 3f) * 0.02f
            val x = Painter.frac(Painter.hash(i) + t * sp) * w * 1.6f - w * 0.3f
            val y = h * (0.5f + Painter.hash(i, 7f) * 0.45f)
            painter.drawCloud(this, x, y, w * (0.12f + Painter.hash(i, 9f) * 0.12f), 0.55f)
        }
        // floating stars and rings drifting upward
        for (i in 0 until 7) {
            item.type = if (i % 3 == 0 && showDiver) ColType.RING else ColType.STAR
            item.r = if (item.type == ColType.RING) w * 0.05f else w * 0.025f
            item.seed = i.toFloat()
            item.x = w * (0.08f + Painter.hash(i, 11f) * 0.84f)
            item.y = h * 1.1f - Painter.frac(Painter.hash(i, 13f) + t * 0.035f) * h * 1.25f
            painter.drawItem(this, item, t)
        }
        if (showDiver) {
            val x = w * 0.5f + sin(t * 0.6f) * w * 0.12f
            val y = h * 0.43f + sin(t * 1.1f) * h * 0.012f
            painter.drawDiver(this, x, y, w * 0.115f, sin(t * 0.6f + 1.2f) * 9f, t, 1f)
        }
        drawRect(Brush.verticalGradient(listOf(Color(0x66000000), Color.Transparent, Color.Transparent, Color(0x99000000))))
    }
}

@Composable
fun MenuScreen(prefs: Prefs, sound: SoundManager?, onPlay: () -> Unit, onLevels: () -> Unit, onPrivacy: () -> Unit, onExit: () -> Unit) {
    BackHandler { onExit() }
    val clock = rememberClock()
    var soundOn by remember { mutableStateOf(prefs.soundOn) }
    var musicOn by remember { mutableStateOf(prefs.musicOn) }
    Box(Modifier.fillMaxSize()) {
        MenuBackground()
        val t by clock
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            val intro = min(1f, t / 0.6f)
            Box(Modifier.offset(y = (sin(t * 1.6f) * 5f).dp).scale(0.7f + 0.3f * intro).alpha(intro)) {
                Title3D("STRATODIVE", 46.sp)
            }
            Label("FREEFALL ODYSSEY", 17.sp, color = Color(0xFFFFD27A), weight = FontWeight.ExtraBold)
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.clip(RoundedCornerShape(20.dp)).background(Color(0x66000000)).padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Canvas(Modifier.size(18.dp)) { Painter().drawStar(this, Offset(size.width / 2, size.height / 2), size.width / 2, true) }
                Spacer(Modifier.width(6.dp))
                Label("${prefs.totalStars()} / 30", 15.sp, weight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.weight(1f))
            val slide = { d: Float -> (1f - min(1f, ((t - d) / 0.5f).coerceAtLeast(0f))) * 300f }
            GameButton("PLAY", onPlay, Modifier.fillMaxWidth().widthIn(max = 360.dp).offset(x = slide(0.2f).dp), height = 66.dp, fontSize = 26.sp)
            Spacer(Modifier.height(14.dp))
            GameButton("LEVELS", onLevels, Modifier.fillMaxWidth().widthIn(max = 360.dp).offset(x = (-slide(0.35f)).dp), top = Palette.Teal, bottom = Palette.TealDeep)
            Spacer(Modifier.height(14.dp))
            GameButton("PRIVACY POLICY", onPrivacy, Modifier.fillMaxWidth().widthIn(max = 360.dp).offset(x = slide(0.5f).dp), top = Color(0xFF4659A8), bottom = Color(0xFF22306B), height = 50.dp, fontSize = 17.sp)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp), modifier = Modifier.alpha(min(1f, (t - 0.6f).coerceAtLeast(0f) * 2f))) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RoundButton({ soundOn = !soundOn; prefs.soundOn = soundOn; sound?.soundOn = soundOn }) { speakerIcon(soundOn) }
                    Label("Sound", 12.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RoundButton({ musicOn = !musicOn; prefs.musicOn = musicOn; sound?.musicOn = musicOn }) { musicIcon(musicOn) }
                    Label("Music", 12.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
