package dev.wifiadmin.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF00629B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1E9FF),
    onPrimaryContainer = Color(0xFF00243D),
    secondary = Color(0xFF455A70),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE9F7),
    onSecondaryContainer = Color(0xFF0F2234),
    tertiary = Color(0xFF5B4F8A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFECE6FF),
    onTertiaryContainer = Color(0xFF1F1642),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF4F8FD),
    onBackground = Color(0xFF0F1B2B),
    surface = Color(0xFFF4F8FD),
    onSurface = Color(0xFF0F1B2B),
    surfaceVariant = Color(0xFFDCE6F2),
    onSurfaceVariant = Color(0xFF44566C),
    outline = Color(0xFF6B7D92),
    outlineVariant = Color(0xFFC3D1E0),
    // Material 3 surface containers expressed as real roles.
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F6FC),
    surfaceContainer = Color(0xFFE8F1FA),
    surfaceContainerHigh = Color(0xFFDCE8F5),
    surfaceContainerHighest = Color(0xFFCFE0F0),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF64B5FF),
    onPrimary = Color(0xFF002F4F),
    primaryContainer = Color(0xFF0F3A68),
    onPrimaryContainer = Color(0xFFD6EAFF),
    secondary = Color(0xFFAEC5DE),
    onSecondary = Color(0xFF1A2E42),
    secondaryContainer = Color(0xFF1E324B),
    onSecondaryContainer = Color(0xFFD8E7F7),
    tertiary = Color(0xFFC8BEFF),
    onTertiary = Color(0xFF2D2258),
    tertiaryContainer = Color(0xFF2D2754),
    onTertiaryContainer = Color(0xFFE8E2FF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5C151B),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF091220),
    onBackground = Color(0xFFE9F0F8),
    surface = Color(0xFF091220),
    onSurface = Color(0xFFE9F0F8),
    surfaceVariant = Color(0xFF24344B),
    onSurfaceVariant = Color(0xFFA9BAD0),
    outline = Color(0xFF6E829C),
    outlineVariant = Color(0xFF2A3D58),
    // Material 3 surface containers expressed as real roles.
    surfaceContainerLowest = Color(0xFF060D18),
    surfaceContainerLow = Color(0xFF0D1829),
    surfaceContainer = Color(0xFF122036),
    surfaceContainerHigh = Color(0xFF182A45),
    surfaceContainerHighest = Color(0xFF1F3556),
)

private val AppTypography = Typography(
    displayLarge = TextStyle(
        fontSize = 36.sp,
        lineHeight = 44.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.25).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    ),
    titleLarge = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(WifiDims.RadiusSm),
    medium = RoundedCornerShape(WifiDims.RadiusMd),
    large = RoundedCornerShape(WifiDims.RadiusCard),
    extraLarge = RoundedCornerShape(WifiDims.RadiusHero),
)

@Composable
fun WifiAdminTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // The brand palette stays stable: dynamic colour follows the wallpaper
    // on Android 12+ and would erase the WiFi Admin identity and the
    // contrast validated for the presence badges.
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    val glassColors = if (darkTheme) DarkGlassColors else LightGlassColors

    CompositionLocalProvider(LocalGlassColors provides glassColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
