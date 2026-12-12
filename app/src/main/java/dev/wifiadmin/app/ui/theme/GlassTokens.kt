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
    backdropTop = Color(0xFFE6F0FB),
    backdropBottom = Color(0xFFF6F9FE),
    orbPrimary = Color(0x3338BDF8),
    orbSecondary = Color(0x216366F1),
    standardFill = Color(0xEBFFFFFF),
    elevatedFill = Color(0xFAFFFFFF),
    tintedTop = Color(0xE0D4EBFF),
    tintedBottom = Color(0xE8EEF6FF),
    warningFill = Color(0xDEFFF3DF),
    errorFill = Color(0xE6FFE5E3),
    borderTop = Color(0xF2FFFFFF),
    borderBottom = Color(0x2E00629B),
    tintedBorderTop = Color(0xF2FFFFFF),
    tintedBorderBottom = Color(0x4700629B),
    warningBorder = Color(0x4DB45309),
    errorBorder = Color(0x4DBA1A1A),
    navBarFill = Color(0xFFFFFFFF),
    navBarBorderTop = Color(0xFFFFFFFF),
    navBarBorderBottom = Color(0x3300629B),
    navActivePill = Color(0x2400629B),
    navActiveContent = Color(0xFF005587),
    navInactiveContent = Color(0xFF53657B),
    pillFill = Color(0x1400629B),
    divider = Color(0x1F0F1B2B),
    band24 = Color(0xFF0284C7),
    band5 = Color(0xFF4F46E5),
    signalGood = Color(0xFF1E7E34),
    signalMedium = Color(0xFFB45309),
    signalWeak = Color(0xFFC62828),
)

val DarkGlassColors = GlassColors(
    isDark = true,
    backdropTop = Color(0xFF070E1A),
    backdropBottom = Color(0xFF0E1B30),
    orbPrimary = Color(0x2B1E6FFF),
    orbSecondary = Color(0x1F5B4FE9),
    standardFill = Color(0xE0122138),
    elevatedFill = Color(0xF5172A47),
    tintedTop = Color(0xD10F3666),
    tintedBottom = Color(0xCC142642),
    warningFill = Color(0xC7342510),
    errorFill = Color(0xCC3C161A),
    borderTop = Color(0x33FFFFFF),
    borderBottom = Color(0x0DFFFFFF),
    tintedBorderTop = Color(0x597AC2FF),
    tintedBorderBottom = Color(0x147AC2FF),
    warningBorder = Color(0x52F59E0B),
    errorBorder = Color(0x59F87171),
    navBarFill = Color(0xFF14243D),
    navBarBorderTop = Color(0x3DFFFFFF),
    navBarBorderBottom = Color(0x12FFFFFF),
    navActivePill = Color(0x3364B5FF),
    navActiveContent = Color(0xFF8ACAFF),
    navInactiveContent = Color(0xFF93A7C0),
    pillFill = Color(0x1FFFFFFF),
    divider = Color(0x24FFFFFF),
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
