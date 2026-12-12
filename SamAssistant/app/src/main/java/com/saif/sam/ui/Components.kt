package com.saif.sam.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Floating pill navigation bar with a sliding, expanding active tab. */
@Composable
fun SamNavBar(items: List<Pair<String, ImageVector>>, selected: Int, onSelect: (Int) -> Unit) {
    val p = LocalSam.current
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 10.dp)) {
        Row(
            Modifier.fillMaxWidth()
                .shadow(22.dp, RoundedCornerShape(32.dp), ambientColor = p.accent.copy(alpha = 0.35f), spotColor = p.accent.copy(alpha = 0.35f))
                .clip(RoundedCornerShape(32.dp)).background(p.surface)
                .border(1.dp, p.stroke, RoundedCornerShape(32.dp)).padding(6.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { i, (label, icon) ->
                val sel = i == selected
                val w by animateDpAsState(if (sel) 138.dp else 58.dp, spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow), label = "w")
                val tint by animateColorAsState(if (sel) Color.White else p.textDim, tween(180), label = "t")
                Row(
                    Modifier.height(52.dp).width(w).clip(RoundedCornerShape(26.dp))
                        .background(if (sel) p.accentBrush else SolidColor(Color.Transparent))
                        .clickable(remember { MutableInteractionSource() }, null) { onSelect(i) },
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, label, tint = tint, modifier = Modifier.size(24.dp))
                    AnimatedVisibility(sel, enter = expandHorizontally(tween(200)) + fadeIn(tween(200)), exit = shrinkHorizontally(tween(150)) + fadeOut(tween(120))) {
                        Row { Spacer(Modifier.width(8.dp)); Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1) }
                    }
                }
            }
        }
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val p = LocalSam.current
    Row(modifier.clip(RoundedCornerShape(50)).background(p.surfaceHi).border(1.dp, p.stroke, RoundedCornerShape(50)).padding(4.dp)) {
        options.forEachIndexed { i, o ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(50))
                    .background(if (sel) p.accentBrush else SolidColor(Color.Transparent))
                    .clickable { onSelect(i) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) { Text(o, color = if (sel) Color.White else p.textDim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) }
        }
    }
}

@Composable
fun Chip(text: String, color: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f)).padding(horizontal = 9.dp, vertical = 3.dp)) {
        Text(text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, letterSpacing = 0.5.sp)
    }
}

