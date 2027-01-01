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
    val cardBg: Color,
    val cardHigh: Color,
    val glassFill: Color,
    val glassBorder: Color,
    val pillActiveBg: Color,
    val pillActiveFg: Color,
    val accent: Color,
    val accentSoft: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val gold: Color = Color(0xFFF59E0B),
    val success: Color = Color(0xFF10B981),
    val warning: Color = Color(0xFFF59E0B),
    val danger: Color = Color(0xFFEF4444),
    val glassMode: GlassMode = GlassMode.REDUCED
)

val LocalDayVerseTokens = staticCompositionLocalOf {
    tokensFor(ThemePalette.ROSE, GlassMode.REDUCED)
}

fun tokensFor(palette: ThemePalette, glass: GlassMode): DayVerseTokens {
    val alpha = when (glass) {
        GlassMode.ON -> 0.78f
        GlassMode.REDUCED -> 0.94f
        GlassMode.OFF -> 1.0f
    }
    return when (palette) {
        ThemePalette.ROSE -> DayVerseTokens(
            bg = Color(0xFF19110F),
            bgElevated = Color(0xFF231815),
            cardBg = Color(0xFF2B1E1A),
            cardHigh = Color(0xFF362621),
            glassFill = Color(0xFF2B1E1A).copy(alpha = alpha),
            glassBorder = Color(0xFFD4A59A).copy(alpha = if (glass == GlassMode.OFF) 0.14f else 0.10f),
            pillActiveBg = Color(0xFF6B4C45),
            pillActiveFg = Color(0xFFFBEAE6),
            accent = Color(0xFFD8ACA2),
            accentSoft = Color(0xFF6B4C45).copy(alpha = 0.55f),
            textPrimary = Color(0xFFF5ECE9),
            textMuted = Color(0xFFB59F98),
            gold = Color(0xFFFBBF24),
            glassMode = glass
        )
        ThemePalette.OBSIDIAN -> DayVerseTokens(
            bg = Color(0xFF0A0D12),
            bgElevated = Color(0xFF121822),
            cardBg = Color(0xFF161E2B),
            cardHigh = Color(0xFF1E293B),
            glassFill = Color(0xFF161E2B).copy(alpha = alpha),
            glassBorder = Color.White.copy(alpha = if (glass == GlassMode.OFF) 0.14f else 0.10f),
            pillActiveBg = Color(0xFF1E3A5F),
            pillActiveFg = Color(0xFFE0F2FE),
            accent = Color(0xFF38BDF8),
            accentSoft = Color(0xFF38BDF8).copy(alpha = 0.18f),
            textPrimary = Color(0xFFF1F5F9),
            textMuted = Color(0xFF94A3B8),
            glassMode = glass
        )
        ThemePalette.OCEAN -> DayVerseTokens(
            bg = Color(0xFF06131B),
            bgElevated = Color(0xFF0C2230),
            cardBg = Color(0xFF102A3A),
            cardHigh = Color(0xFF16384C),
            glassFill = Color(0xFF102A3A).copy(alpha = alpha),
            glassBorder = Color(0xFF67E8F9).copy(alpha = if (glass == GlassMode.OFF) 0.22f else 0.14f),
            pillActiveBg = Color(0xFF155E75),
            pillActiveFg = Color(0xFFCFFAFE),
            accent = Color(0xFF22D3EE),
            accentSoft = Color(0xFF22D3EE).copy(alpha = 0.20f),
            textPrimary = Color(0xFFE6F4F8),
            textMuted = Color(0xFF8FB0BF),
            glassMode = glass
        )
        ThemePalette.VIOLET -> DayVerseTokens(
            bg = Color(0xFF0E0918),
            bgElevated = Color(0xFF1A122C),
            cardBg = Color(0xFF211738),
            cardHigh = Color(0xFF2B1F49),
            glassFill = Color(0xFF211738).copy(alpha = alpha),
            glassBorder = Color(0xFFC4B5FD).copy(alpha = 0.14f),
            pillActiveBg = Color(0xFF4C1D95),
            pillActiveFg = Color(0xFFEDE9FE),
            accent = Color(0xFFA78BFA),
            accentSoft = Color(0xFFA78BFA).copy(alpha = 0.20f),
            textPrimary = Color(0xFFF3EFFE),
            textMuted = Color(0xFFA89CC4),
            glassMode = glass
        )
        ThemePalette.EMERALD -> DayVerseTokens(
            bg = Color(0xFF061411),
            bgElevated = Color(0xFF0E2620),
            cardBg = Color(0xFF123028),
            cardHigh = Color(0xFF193F35),
            glassFill = Color(0xFF123028).copy(alpha = alpha),
            glassBorder = Color(0xFF6EE7B7).copy(alpha = 0.14f),
            pillActiveBg = Color(0xFF065F46),
            pillActiveFg = Color(0xFFD1FAE5),
            accent = Color(0xFF34D399),
            accentSoft = Color(0xFF34D399).copy(alpha = 0.20f),
            textPrimary = Color(0xFFECFDF5),
            textMuted = Color(0xFF8AB5A6),
            glassMode = glass
        )
        ThemePalette.OLED -> DayVerseTokens(
            bg = Color(0xFF000000),
            bgElevated = Color(0xFF0C0C0E),
            cardBg = Color(0xFF141418),
            cardHigh = Color(0xFF1D1D22),
            glassFill = Color(0xFF141418).copy(alpha = alpha),
            glassBorder = Color.White.copy(alpha = 0.12f),
            pillActiveBg = Color(0xFF2E2E36),
            pillActiveFg = Color(0xFFFFFFFF),
            accent = Color(0xFFE6B8AD),
            accentSoft = Color(0xFFE6B8AD).copy(alpha = 0.18f),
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
        primary = tokens.pillActiveBg,
        onPrimary = tokens.pillActiveFg,
        primaryContainer = tokens.pillActiveBg,
        onPrimaryContainer = tokens.pillActiveFg,
        secondary = tokens.accent,
        background = tokens.bg,
        onBackground = tokens.textPrimary,
        surface = tokens.cardBg,
        onSurface = tokens.textPrimary,
        surfaceVariant = tokens.cardHigh,
        onSurfaceVariant = tokens.textMuted,
        outline = tokens.glassBorder
    )
    CompositionLocalProvider(LocalDayVerseTokens provides tokens) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
