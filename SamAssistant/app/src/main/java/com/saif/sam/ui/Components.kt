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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.scale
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

/** Icon-only floating dock: a glowing green circle slides to the selected tab. */
@Composable
fun SamNavBar(items: List<Pair<String, ImageVector>>, selected: Int, onSelect: (Int) -> Unit) {
    val p = LocalSam.current
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        val slot = 72.dp
        Box(
            Modifier.width(slot * items.size + 16.dp).height(72.dp)
                .shadow(24.dp, RoundedCornerShape(36.dp), ambientColor = p.accent.copy(alpha = 0.4f), spotColor = p.accent.copy(alpha = 0.4f))
                .clip(RoundedCornerShape(36.dp)).background(p.surface)
                .border(1.dp, p.stroke, RoundedCornerShape(36.dp)).padding(8.dp)
        ) {
            val x by animateDpAsState(slot * selected, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium), label = "x")
            Box(
                Modifier.offset(x = x + 8.dp).size(56.dp)
                    .shadow(14.dp, CircleShape, ambientColor = p.accent, spotColor = p.accent)
                    .clip(CircleShape).background(p.accentBrush)
            )
            Row {
                items.forEachIndexed { i, (label, icon) ->
                    val sel = i == selected
                    val tint by animateColorAsState(if (sel) Color.White else p.textDim, tween(160), label = "t")
                    val scale by androidx.compose.animation.core.animateFloatAsState(if (sel) 1.12f else 1f, spring(dampingRatio = 0.5f), label = "s")
                    Box(
                        Modifier.width(slot).height(56.dp).clickable(remember { MutableInteractionSource() }, null) { onSelect(i) },
                        contentAlignment = Alignment.Center
                    ) { Icon(icon, label, tint = tint, modifier = Modifier.size(26.dp).scale(scale)) }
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

