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
    backdropTop = Color(0xFFF3F6FA),
    backdropBottom = Color(0xFFE4ECF5),
    orbPrimary = Color(0x4D7DD3FC),
    orbSecondary = Color(0x38A5B4FC),
    standardFill = Color(0x99FFFFFF),
    elevatedFill = Color(0xB8FFFFFF),
    tintedTop = Color(0xB3DCEEFF),
    tintedBottom = Color(0x9EEFF6FF),
    warningFill = Color(0xCCFFF1D6),
    errorFill = Color(0xD4FFE2DF),
    borderTop = Color(0xFFFFFFFF),
    borderBottom = Color(0x4D00629B),
    tintedBorderTop = Color(0xFFFFFFFF),
    tintedBorderBottom = Color(0x5900629B),
    warningBorder = Color(0x5CB45309),
    errorBorder = Color(0x5CBA1A1A),
    navBarFill = Color(0xADFFFFFF),
    navBarBorderTop = Color(0xFFFFFFFF),
    navBarBorderBottom = Color(0x4D00629B),
    navActivePill = Color(0x2B00629B),
    navActiveContent = Color(0xFF005587),
    navInactiveContent = Color(0xFF42566D),
    pillFill = Color(0x2100629B),
    divider = Color(0x240F1B2B),
    band24 = Color(0xFF0284C7),
    band5 = Color(0xFF4F46E5),
    signalGood = Color(0xFF1E7E34),
    signalMedium = Color(0xFFB45309),
    signalWeak = Color(0xFFB71C1C),
)

val DarkGlassColors = GlassColors(
    isDark = true,
    backdropTop = Color(0xFF070B12),
    backdropBottom = Color(0xFF0F1726),
    orbPrimary = Color(0x421D4ED8),
    orbSecondary = Color(0x360F766E),
    standardFill = Color(0x8F132642),
    elevatedFill = Color(0xAD132642),
    tintedTop = Color(0xA6114078),
    tintedBottom = Color(0x94162B4D),
    warningFill = Color(0xBA382710),
    errorFill = Color(0xBF40171C),
    borderTop = Color(0x52FFFFFF),
    borderBottom = Color(0x14FFFFFF),
    tintedBorderTop = Color(0x7880C8FF),
    tintedBorderBottom = Color(0x1F80C8FF),
    warningBorder = Color(0x66F59E0B),
    errorBorder = Color(0x66F87171),
    navBarFill = Color(0xB8132642),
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
