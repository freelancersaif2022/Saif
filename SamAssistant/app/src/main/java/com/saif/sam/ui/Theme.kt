package com.saif.sam.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object SamColors {
    val Bg = Color(0xFF05060F)
    val Surface = Color(0xFF0E1022)
    val SurfaceHi = Color(0xFF161936)
    val Stroke = Color(0x22FFFFFF)
    val Text = Color(0xFFEDEEFF)
    val TextDim = Color(0xFF9497B8)
    val Accent = Color(0xFF7C5CFF)
    val Cyan = Color(0xFF6EF3FF)
    val Good = Color(0xFF3BE0A0)
    val Warn = Color(0xFFFFB84D)
    val Bad = Color(0xFFFF5C7A)
}

@Composable
fun SamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = SamColors.Accent,
            secondary = SamColors.Cyan,
            background = SamColors.Bg,
            surface = SamColors.Surface,
            surfaceVariant = SamColors.SurfaceHi,
            onPrimary = Color.White,
            onBackground = SamColors.Text,
            onSurface = SamColors.Text,
            onSurfaceVariant = SamColors.TextDim,
            outline = SamColors.Stroke,
        ),
        content = content,
    )
}
