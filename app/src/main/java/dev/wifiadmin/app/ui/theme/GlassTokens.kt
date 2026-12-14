package dev.wifiadmin.app.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Glassmorphism surface, border and backdrop tokens for Light and Dark themes.
 *
 * All translucencies live here rather than applying ad-hoc alpha on Material
 * surfaceVariant roles, keeping contrast audited and static boundary checks green.
 */
@Immutable
data class GlassColors(
    val isDark: Boolean,
    val backdropTop: Color,
    val backdropBottom: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val standardFill: Color,
    val elevatedFill: Color,
    val tintedTop: Color,
    val tintedBottom: Color,
    val warningFill: Color,
    val errorFill: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val tintedBorderTop: Color,
    val tintedBorderBottom: Color,
    val warningBorder: Color,
    val errorBorder: Color,
    val navBarFill: Color,
    val navBarBorderTop: Color,
    val navBarBorderBottom: Color,
    val navActivePill: Color,
    val navActiveContent: Color,
    val navInactiveContent: Color,
    val pillFill: Color,
    val divider: Color,
    val band24: Color,
    val band5: Color,
    val signalGood: Color,
    val signalMedium: Color,
    val signalWeak: Color,
)

val LightGlassColors = GlassColors(
    isDark = false,
    backdropTop = Color(0xFFF4F7F9),
    backdropBottom = Color(0xFFE5EEF2),
    orbPrimary = Color(0x475EEAD4),
    orbSecondary = Color(0x3638BDF8),
    standardFill = Color(0x99FFFFFF),
    elevatedFill = Color(0xB8FFFFFF),
    tintedTop = Color(0xB3D5F5F8),
    tintedBottom = Color(0x9EEAF8FA),
    warningFill = Color(0xCCFFF1D6),
    errorFill = Color(0xD4FFE2DF),
    borderTop = Color(0xFFFFFFFF),
    borderBottom = Color(0x4D007A8C),
    tintedBorderTop = Color(0xFFFFFFFF),
    tintedBorderBottom = Color(0x59007A8C),
    warningBorder = Color(0x5CB45309),
    errorBorder = Color(0x5CBA1A1A),
    navBarFill = Color(0xADFFFFFF),
    navBarBorderTop = Color(0xFFFFFFFF),
    navBarBorderBottom = Color(0x4D007A8C),
    navActivePill = Color(0x26007A8C),
    navActiveContent = Color(0xFF006776),
    navInactiveContent = Color(0xFF475569),
    pillFill = Color(0x1F007A8C),
    divider = Color(0x240F172A),
    band24 = Color(0xFF0284C7),
    band5 = Color(0xFF0F766E),
    signalGood = Color(0xFF15803D),
    signalMedium = Color(0xFFB45309),
    signalWeak = Color(0xFFB71C1C),
)

val DarkGlassColors = GlassColors(
    isDark = true,
    backdropTop = Color(0xFF070C12),
    backdropBottom = Color(0xFF0D1821),
    orbPrimary = Color(0x3D0E7490),
    orbSecondary = Color(0x330F766E),
    standardFill = Color(0x8F11202E),
    elevatedFill = Color(0xAD11202E),
    tintedTop = Color(0xA60D4A52),
    tintedBottom = Color(0x94122636),
    warningFill = Color(0xBA382710),
    errorFill = Color(0xBF40171C),
    borderTop = Color(0x52FFFFFF),
    borderBottom = Color(0x14FFFFFF),
    tintedBorderTop = Color(0x785EEAD4),
    tintedBorderBottom = Color(0x1F5EEAD4),
    warningBorder = Color(0x66F59E0B),
    errorBorder = Color(0x66F87171),
    navBarFill = Color(0xB811202E),
    navBarBorderTop = Color(0x57FFFFFF),
    navBarBorderBottom = Color(0x17FFFFFF),
    navActivePill = Color(0x362DD4BF),
    navActiveContent = Color(0xFF5EEAD4),
    navInactiveContent = Color(0xFF94A3B8),
    pillFill = Color(0x26FFFFFF),
    divider = Color(0x29FFFFFF),
    band24 = Color(0xFF38BDF8),
    band5 = Color(0xFF2DD4BF),
    signalGood = Color(0xFF4ADE80),
    signalMedium = Color(0xFFFBBF24),
    signalWeak = Color(0xFFF87171),
)

val LocalGlassColors = staticCompositionLocalOf { LightGlassColors }

object WifiAdminGlass {
    val colors: GlassColors
        @Composable get() = LocalGlassColors.current
}
