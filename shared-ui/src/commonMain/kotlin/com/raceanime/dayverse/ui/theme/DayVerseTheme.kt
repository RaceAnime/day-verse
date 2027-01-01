package com.raceanime.dayverse.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.raceanime.dayverse.core.model.GlassMode
import com.raceanime.dayverse.core.model.ThemePalette

@Immutable
data class DayVerseTokens(
    val bg: Color,
    val bgElevated: Color,
    val glassFill: Color,
    val glassBorder: Color,
    val accent: Color,
    val accentSoft: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val success: Color = Color(0xFF10B981),
    val warning: Color = Color(0xFFF59E0B),
    val danger: Color = Color(0xFFEF4444),
    val glassMode: GlassMode = GlassMode.ON
)

val LocalDayVerseTokens = staticCompositionLocalOf {
    tokensFor(ThemePalette.OCEAN, GlassMode.ON)
}

fun tokensFor(palette: ThemePalette, glass: GlassMode): DayVerseTokens {
    val alpha = when (glass) {
        GlassMode.ON -> 0.68f
        GlassMode.REDUCED -> 0.88f
        GlassMode.OFF -> 1.0f
    }
    return when (palette) {
        ThemePalette.OBSIDIAN -> DayVerseTokens(
            bg = Color(0xFF0A0D12),
            bgElevated = Color(0xFF121822),
            glassFill = Color(0xFF161E2B).copy(alpha = alpha),
            glassBorder = Color.White.copy(alpha = if (glass == GlassMode.OFF) 0.14f else 0.10f),
            accent = Color(0xFF38BDF8),
            accentSoft = Color(0xFF38BDF8).copy(alpha = 0.16f),
            textPrimary = Color(0xFFF1F5F9),
            textMuted = Color(0xFF94A3B8),
            glassMode = glass
        )
        ThemePalette.OCEAN -> DayVerseTokens(
            bg = Color(0xFF06131B),
            bgElevated = Color(0xFF0C2230),
            glassFill = Color(0xFF102A3A).copy(alpha = alpha),
            glassBorder = Color(0xFF67E8F9).copy(alpha = if (glass == GlassMode.OFF) 0.22f else 0.14f),
            accent = Color(0xFF22D3EE),
            accentSoft = Color(0xFF22D3EE).copy(alpha = 0.18f),
            textPrimary = Color(0xFFE6F4F8),
            textMuted = Color(0xFF8FB0BF),
            glassMode = glass
        )
        ThemePalette.VIOLET -> DayVerseTokens(
            bg = Color(0xFF0E0918),
            bgElevated = Color(0xFF1A122C),
            glassFill = Color(0xFF211738).copy(alpha = alpha),
            glassBorder = Color(0xFFC4B5FD).copy(alpha = 0.14f),
            accent = Color(0xFFA78BFA),
            accentSoft = Color(0xFFA78BFA).copy(alpha = 0.18f),
            textPrimary = Color(0xFFF3EFFE),
            textMuted = Color(0xFFA89CC4),
            glassMode = glass
        )
        ThemePalette.EMERALD -> DayVerseTokens(
            bg = Color(0xFF061411),
            bgElevated = Color(0xFF0E2620),
            glassFill = Color(0xFF123028).copy(alpha = alpha),
            glassBorder = Color(0xFF6EE7B7).copy(alpha = 0.14f),
            accent = Color(0xFF34D399),
            accentSoft = Color(0xFF34D399).copy(alpha = 0.18f),
            textPrimary = Color(0xFFECFDF5),
            textMuted = Color(0xFF8AB5A6),
            glassMode = glass
        )
        ThemePalette.OLED -> DayVerseTokens(
            bg = Color(0xFF000000),
            bgElevated = Color(0xFF0C0C0E),
            glassFill = Color(0xFF141418).copy(alpha = alpha),
            glassBorder = Color.White.copy(alpha = 0.12f),
            accent = Color(0xFF22D3EE),
            accentSoft = Color(0xFF22D3EE).copy(alpha = 0.18f),
            textPrimary = Color(0xFFFFFFFF),
            textMuted = Color(0xFF9CA3AF),
            glassMode = glass
        )
    }
}

@Composable
fun DayVerseTheme(
    palette: ThemePalette,
    glassMode: GlassMode,
    content: @Composable () -> Unit
) {
    val tokens = tokensFor(palette, glassMode)
    val scheme = darkColorScheme(
        primary = tokens.accent,
        onPrimary = Color(0xFF04141C),
        background = tokens.bg,
        onBackground = tokens.textPrimary,
        surface = tokens.bgElevated,
        onSurface = tokens.textPrimary
    )
    CompositionLocalProvider(LocalDayVerseTokens provides tokens) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
