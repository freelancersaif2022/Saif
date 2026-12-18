package com.nimbusforge.stratodive.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nimbusforge.stratodive.audio.SoundManager
import com.nimbusforge.stratodive.audio.Sfx

val LocalSound = staticCompositionLocalOf<SoundManager?> { null }

object Palette {
    val Orange = Color(0xFFFF7A1A)
    val OrangeDeep = Color(0xFFD9480F)
    val Teal = Color(0xFF1FC8BC)
    val TealDeep = Color(0xFF0B8C84)
    val Navy = Color(0xFF0B1640)
    val Night = Color(0xFF050816)
    val Gold = Color(0xFFFFC233)
    val Sky = Color(0xFF8FD8FF)
}

fun textStyle(size: TextUnit, color: Color = Color.White, weight: FontWeight = FontWeight.Bold, align: TextAlign = TextAlign.Center, shadow: Boolean = true) =
    TextStyle(
        color = color, fontSize = size, fontWeight = weight, textAlign = align,
        shadow = if (shadow) Shadow(Color(0x99000000), Offset(0f, 3f), 6f) else null
    )

@Composable
fun Label(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = Color.White, weight: FontWeight = FontWeight.Bold, align: TextAlign = TextAlign.Center, shadow: Boolean = true) {
    BasicText(text, modifier, style = textStyle(size, color, weight, align, shadow))
}

/** Chunky 3D title text: dark extrusion, orange rim and a glossy sky gradient face. */
@Composable
fun Title3D(text: String, size: TextUnit, modifier: Modifier = Modifier) {
    val base = TextStyle(fontSize = size, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, letterSpacing = 1.sp)
    Box(modifier, contentAlignment = Alignment.Center) {
        BasicText(text, Modifier.offset(0.dp, 6.dp), style = base.copy(color = Color(0xFF7A2A05)))
        BasicText(text, Modifier.offset(0.dp, 3.dp), style = base.copy(color = Palette.OrangeDeep))
        BasicText(text, Modifier.offset(0.dp, 1.5.dp), style = base.copy(color = Palette.Orange))
        BasicText(
            text,
            style = base.copy(
                brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFDDF4FF), Color(0xFF4FB6F5))),
                shadow = Shadow(Color(0x55FFFFFF), Offset(0f, -1f), 2f)
            )
        )
    }
}

@Composable
fun GameButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    top: Color = Palette.Orange,
    bottom: Color = Palette.OrangeDeep,
    height: Dp = 60.dp,
    fontSize: TextUnit = 22.sp,
    enabled: Boolean = true,
) {
    val sound = LocalSound.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.93f else 1f, spring(dampingRatio = 0.45f, stiffness = 900f), label = "btn")
    val shape = RoundedCornerShape(height / 2.4f)
    Box(
        modifier
            .scale(sc)
            .widthIn(min = 120.dp)
            .height(height)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(lerpC(bottom, Color.Black, 0.35f), lerpC(bottom, Color.Black, 0.35f))))
            .clickable(interactionSource = src, indication = null, enabled = enabled) { sound?.play(Sfx.CLICK); onClick() },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .padding(bottom = 5.dp)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(lerpC(top, Color.White, 0.25f), top, bottom)))
                .border(2.dp, Brush.verticalGradient(listOf(Color(0xAAFFFFFF), Color(0x22FFFFFF))), shape),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.align(Alignment.TopCenter).padding(top = 4.dp, start = 14.dp, end = 14.dp).fillMaxWidth().height(height * 0.22f).clip(shape).background(Color(0x33FFFFFF)))
            Label(text, fontSize, weight = FontWeight.Black)
        }
    }
}

fun lerpC(a: Color, b: Color, f: Float) = androidx.compose.ui.graphics.lerp(a, b, f)

/** Round icon button whose glyph is drawn with [icon]. */
@Composable
fun RoundButton(onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 52.dp, top: Color = Color(0xFF3A4C86), bottom: Color = Color(0xFF1B2552), icon: DrawScope.() -> Unit) {
    val sound = LocalSound.current
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val sc by animateFloatAsState(if (pressed) 0.88f else 1f, spring(dampingRatio = 0.45f, stiffness = 900f), label = "rbtn")
    Box(
        modifier
            .scale(sc)
            .size(size)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(lerpC(top, Color.White, 0.2f), top, bottom)))
            .border(2.dp, Color(0x88FFFFFF), CircleShape)
            .clickable(interactionSource = src, indication = null) { sound?.play(Sfx.CLICK); onClick() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(size * 0.5f)) { icon() }
    }
}

fun DrawScope.pauseIcon() {
    val w = size.width
    drawLine(Color.White, Offset(w * 0.3f, w * 0.15f), Offset(w * 0.3f, w * 0.85f), w * 0.2f, StrokeCap.Round)
    drawLine(Color.White, Offset(w * 0.7f, w * 0.15f), Offset(w * 0.7f, w * 0.85f), w * 0.2f, StrokeCap.Round)
}

fun DrawScope.backIcon() {
    val w = size.width
    drawLine(Color.White, Offset(w * 0.62f, w * 0.12f), Offset(w * 0.25f, w * 0.5f), w * 0.17f, StrokeCap.Round)
    drawLine(Color.White, Offset(w * 0.25f, w * 0.5f), Offset(w * 0.62f, w * 0.88f), w * 0.17f, StrokeCap.Round)
}

fun DrawScope.speakerIcon(on: Boolean) {
    val w = size.width
    val p = androidx.compose.ui.graphics.Path().apply {
        moveTo(w * 0.08f, w * 0.36f); lineTo(w * 0.3f, w * 0.36f); lineTo(w * 0.55f, w * 0.12f)
        lineTo(w * 0.55f, w * 0.88f); lineTo(w * 0.3f, w * 0.64f); lineTo(w * 0.08f, w * 0.64f); close()
    }
    drawPath(p, Color.White)
    if (on) {
        drawArc(Color.White, -45f, 90f, false, Offset(w * 0.45f, w * 0.3f), androidx.compose.ui.geometry.Size(w * 0.4f, w * 0.4f), style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.09f, cap = StrokeCap.Round))
        drawArc(Color.White, -45f, 90f, false, Offset(w * 0.4f, w * 0.15f), androidx.compose.ui.geometry.Size(w * 0.7f, w * 0.7f), style = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.09f, cap = StrokeCap.Round))
    } else {
        drawLine(Color(0xFFFF5252), Offset(w * 0.68f, w * 0.32f), Offset(w * 0.98f, w * 0.68f), w * 0.1f, StrokeCap.Round)
        drawLine(Color(0xFFFF5252), Offset(w * 0.98f, w * 0.32f), Offset(w * 0.68f, w * 0.68f), w * 0.1f, StrokeCap.Round)
    }
}

fun DrawScope.musicIcon(on: Boolean) {
    val w = size.width
    drawLine(Color.White, Offset(w * 0.38f, w * 0.78f), Offset(w * 0.38f, w * 0.12f), w * 0.09f, StrokeCap.Round)
    drawLine(Color.White, Offset(w * 0.82f, w * 0.68f), Offset(w * 0.82f, w * 0.04f), w * 0.09f, StrokeCap.Round)
    drawLine(Color.White, Offset(w * 0.38f, w * 0.12f), Offset(w * 0.82f, w * 0.04f), w * 0.14f, StrokeCap.Round)
    drawCircle(Color.White, w * 0.15f, Offset(w * 0.25f, w * 0.8f))
    drawCircle(Color.White, w * 0.15f, Offset(w * 0.69f, w * 0.7f))
    if (!on) drawLine(Color(0xFFFF5252), Offset(w * 0.05f, w * 0.05f), Offset(w * 0.95f, w * 0.95f), w * 0.1f, StrokeCap.Round)
}

/** Dimmed overlay with a glossy card. */
@Composable
fun Popup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0xAA02040E))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
        contentAlignment = Alignment.Center
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            modifier
                .padding(24.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF2B4A9E), Color(0xFF16245C), Color(0xFF0C1438))))
                .border(3.dp, Brush.verticalGradient(listOf(Color(0xFF9FDCFF), Color(0xFF3557B8))), shape)
                .padding(horizontal = 22.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content
        )
    }
}

@Composable
fun BoxScope.Ribbon(text: String) {
    Box(
        Modifier
            .align(Alignment.TopCenter)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(Palette.Orange, Palette.OrangeDeep)))
            .padding(horizontal = 18.dp, vertical = 6.dp)
    ) { Label(text, 18.sp, weight = FontWeight.Black) }
}
