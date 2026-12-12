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
    backdropTop = Color(0xFFDCEBFB),
    backdropBottom = Color(0xFFF0F5FD),
    orbPrimary = Color(0x5238BDF8),
    orbSecondary = Color(0x3D818CF8),
    standardFill = Color(0xADFFFFFF),
    elevatedFill = Color(0xC7FFFFFF),
    tintedTop = Color(0xC7C8E6FF),
    tintedBottom = Color(0xB8E6F2FF),
    warningFill = Color(0xCCFFF1D6),
    errorFill = Color(0xD4FFE2DF),
    borderTop = Color(0xFAFFFFFF),
    borderBottom = Color(0x4000629B),
    tintedBorderTop = Color(0xFAFFFFFF),
    tintedBorderBottom = Color(0x5900629B),
    warningBorder = Color(0x5CB45309),
    errorBorder = Color(0x5CBA1A1A),
    navBarFill = Color(0xD1FFFFFF),
    navBarBorderTop = Color(0xFFFFFFFF),
    navBarBorderBottom = Color(0x4200629B),
    navActivePill = Color(0x2B00629B),
    navActiveContent = Color(0xFF005587),
    navInactiveContent = Color(0xFF4B5F76),
    pillFill = Color(0x1C00629B),
    divider = Color(0x220F1B2B),
    band24 = Color(0xFF0284C7),
    band5 = Color(0xFF4F46E5),
    signalGood = Color(0xFF1E7E34),
    signalMedium = Color(0xFFB45309),
    signalWeak = Color(0xFFC62828),
)

val DarkGlassColors = GlassColors(
    isDark = true,
    backdropTop = Color(0xFF060D1A),
    backdropBottom = Color(0xFF0E1B33),
    orbPrimary = Color(0x4A2563EB),
    orbSecondary = Color(0x3B7C3AED),
    standardFill = Color(0xA6132540),
    elevatedFill = Color(0xC2182E4F),
    tintedTop = Color(0xB8114078),
    tintedBottom = Color(0xA8162B4D),
    warningFill = Color(0xBA382710),
    errorFill = Color(0xBF40171C),
    borderTop = Color(0x52FFFFFF),
    borderBottom = Color(0x14FFFFFF),
    tintedBorderTop = Color(0x7880C8FF),
    tintedBorderBottom = Color(0x1F80C8FF),
    warningBorder = Color(0x66F59E0B),
    errorBorder = Color(0x66F87171),
    navBarFill = Color(0xCC132642),
    navBarBorderTop = Color(0x57FFFFFF),
    navBarBorderBottom = Color(0x17FFFFFF),
    navActivePill = Color(0x3B64B5FF),
    navActiveContent = Color(0xFF8ACAFF),
    navInactiveContent = Color(0xFF93A7C0),
    pillFill = Color(0x26FFFFFF),
    divider = Color(0x29FFFFFF),
    band24 = Color(0xFF38BDF8),
    band5 = Color(0xFF818CF8),
    signalGood = Color(0xFF4ADE80),
    signalMedium = Color(0xFFFBBF24),
    signalWeak = Color(0xFFF87171),
)

val LocalGlassColors = staticCompositionLocalOf { LightGlassColors }

object WifiAdminGlass {
    val colors: GlassColors
        @Composable get() = LocalGlassColors.current
}
