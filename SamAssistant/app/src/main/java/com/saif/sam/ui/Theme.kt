package com.saif.sam.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.saif.sam.core.Prefs
import com.saif.sam.core.ThemeMode

data class SamPalette(
    val isDark: Boolean,
    val bg: Color, val bg2: Color,
    val surface: Color, val surfaceHi: Color,
    val stroke: Color,
    val text: Color, val textDim: Color,
    val accent: Color, val accent2: Color, val accentDeep: Color,
    val good: Color, val warn: Color, val bad: Color,
) {
    val accentBrush get() = Brush.linearGradient(listOf(accent, accent2))
    val deepBrush get() = Brush.linearGradient(listOf(Color(0xFF053B27), Color(0xFF0B5E3F), Color(0xFF0E7A52)))
    val bgBrush get() = Brush.verticalGradient(listOf(bg2, bg, bg))
}

val LightPalette = SamPalette(
    isDark = false,
    bg = Color(0xFFF3F8F5), bg2 = Color(0xFFDDF5E8),
    surface = Color(0xFFFFFFFF), surfaceHi = Color(0xFFEFF6F2),
    stroke = Color(0x1A0B3D2A),
    text = Color(0xFF0B1D15), textDim = Color(0xFF5E7268),
    accent = Color(0xFF00B86B), accent2 = Color(0xFF00D9A6), accentDeep = Color(0xFF07563A),
    good = Color(0xFF00B86B), warn = Color(0xFFF59E0B), bad = Color(0xFFE5484D),
)

val DarkPalette = SamPalette(
    isDark = true,
    bg = Color(0xFF040A07), bg2 = Color(0xFF0A2216),
    surface = Color(0xFF0C1712), surfaceHi = Color(0xFF13241B),
    stroke = Color(0x1FFFFFFF),
    text = Color(0xFFEAF8F0), textDim = Color(0xFF8AA698),
    accent = Color(0xFF1EE38C), accent2 = Color(0xFF5CFFCB), accentDeep = Color(0xFF0B5E3F),
    good = Color(0xFF1EE38C), warn = Color(0xFFFFB84D), bad = Color(0xFFFF5C7A),
)

val LocalSam = staticCompositionLocalOf { LightPalette }

@Composable
fun SamTheme(content: @Composable () -> Unit) {
    val mode by Prefs.theme.collectAsState()
    val dark = when (mode) { ThemeMode.DARK -> true; ThemeMode.LIGHT -> false; ThemeMode.SYSTEM -> isSystemInDarkTheme() }
    val p = if (dark) DarkPalette else LightPalette
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    val scheme = if (dark) darkColorScheme(
        primary = p.accent, secondary = p.accent2, background = p.bg, surface = p.surface,
        surfaceVariant = p.surfaceHi, onPrimary = Color.White, onBackground = p.text, onSurface = p.text,
        onSurfaceVariant = p.textDim, outline = p.stroke,
    ) else lightColorScheme(
        primary = p.accent, secondary = p.accent2, background = p.bg, surface = p.surface,
        surfaceVariant = p.surfaceHi, onPrimary = Color.White, onBackground = p.text, onSurface = p.text,
        onSurfaceVariant = p.textDim, outline = p.stroke,
    )
    CompositionLocalProvider(LocalSam provides p) { MaterialTheme(colorScheme = scheme, content = content) }
}
