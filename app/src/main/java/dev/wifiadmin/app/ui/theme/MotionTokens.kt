package dev.wifiadmin.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing

/**
 * Centralized motion tokens for WiFi Admin (Operate mode).
 *
 * Every animation passes through [dev.wifiadmin.app.ui.components.rememberFadeMillis]
 * so all durations collapse to 0 ms when Android's reduced-motion setting
 * (`ANIMATOR_DURATION_SCALE == 0`) is enabled.
 */
object WifiMotion {
    const val DurationMicro = 120
    const val DurationShort = 180
    const val DurationMedium = 240

    val StandardEasing: Easing = FastOutSlowInEasing
    val DecelerateEasing: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val ExitEasing: Easing = FastOutLinearInEasing
}
