package com.nimbusforge.stratodive.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nimbusforge.stratodive.audio.Sfx
import com.nimbusforge.stratodive.data.Prefs
import com.nimbusforge.stratodive.game.Level
import com.nimbusforge.stratodive.game.Levels
import com.nimbusforge.stratodive.game.Painter
import java.text.NumberFormat
import java.util.Locale

fun fmtMeters(m: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(m) + " m"

@Composable
fun LevelSelectScreen(prefs: Prefs, onBack: () -> Unit, onPick: (Int) -> Unit) {
    BackHandler { onBack() }
    val unlocked = remember { prefs.unlocked }
    Box(Modifier.fillMaxSize()) {
        MenuBackground(showDiver = false)
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundButton(onBack) { backIcon() }
                Spacer(Modifier.width(14.dp))
                Title3D("SELECT JUMP", 30.sp)
            }
            Spacer(Modifier.height(12.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(Levels.all) { lv -> LevelCard(lv, lv.number <= unlocked, prefs.stars(lv.number), prefs.best(lv.number)) { onPick(lv.number) } }
            }
        }
    }
}

@Composable
private fun LevelCard(lv: Level, open: Boolean, stars: Int, best: Int, onClick: () -> Unit) {
    val sound = LocalSound.current
    val shape = RoundedCornerShape(22.dp)
    val painter = remember { Painter() }
    Box(
        Modifier
            .fillMaxWidth()
            .height(150.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(painter.skyTop(lv.startAlt * 0.7f, lv), painter.skyBottom(1000f, lv))))
            .border(2.5.dp, if (open) Color(0xCCFFFFFF) else Color(0x55FFFFFF), shape)
            .clickable { if (open) { sound?.play(Sfx.CLICK); onClick() } else sound?.play(Sfx.HIT, 0.4f) }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // a mini landscape strip at the bottom of each card
            val w = size.width; val h = size.height
            painter.drawTerrain(this, lv, h * 1.02f, w * 0.5f, 0f, w * 0.5f, 0f)
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x88000000)), h * 0.3f, h), Offset(0f, h * 0.3f), Size(w, h * 0.7f))
        }
        Column(Modifier.fillMaxSize().padding(12.dp).alpha(if (open) 1f else 0.55f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Brush.verticalGradient(listOf(Palette.Orange, Palette.OrangeDeep))),
                    contentAlignment = Alignment.Center
                ) { Label("${lv.number}", 18.sp, weight = FontWeight.Black) }
                Spacer(Modifier.width(8.dp))
                Label(fmtMeters(lv.startAlt), 13.sp, weight = FontWeight.ExtraBold, color = Color(0xFFFFE6B0))
            }
            Spacer(Modifier.weight(1f))
            Label(lv.name, 17.sp, weight = FontWeight.Black)
            Label(lv.place, 12.sp, color = Color(0xDDFFFFFF), weight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(66.dp, 20.dp)) {
                    for (i in 0 until 3) painter.drawStar(this, Offset(size.height / 2 + i * size.height * 1.1f, size.height / 2), size.height / 2, i < stars)
                }
                if (best > 0) Label("$best", 12.sp, color = Color(0xFFFFE6B0))
            }
        }
        if (!open) {
            Canvas(Modifier.size(44.dp).align(Alignment.Center)) {
                val w = size.width
                drawArc(Color.White, 180f, 180f, false, Offset(w * 0.25f, w * 0.08f), Size(w * 0.5f, w * 0.55f), style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.1f))
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFFD54F), Color(0xFFFF8F00))), Offset(w * 0.15f, w * 0.4f), Size(w * 0.7f, w * 0.55f), CornerRadius(w * 0.1f))
                drawCircle(Color(0xFF6D3B00), w * 0.07f, Offset(w * 0.5f, w * 0.62f))
            }
        }
    }
}
