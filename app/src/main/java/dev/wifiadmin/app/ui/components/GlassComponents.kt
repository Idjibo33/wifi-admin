package dev.wifiadmin.app.ui.components

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import dev.wifiadmin.app.data.VPN_MAY_AFFECT_MESSAGE
import dev.wifiadmin.app.ui.theme.WifiAdminGlass
import dev.wifiadmin.app.ui.theme.WifiDims

/**
 * Hierarchy of glass surfaces in WiFi Admin.
 *
 * Glass is used deliberately to establish visual hierarchy, never as
 * uniform decoration over every widget.
 */
enum class GlassTier {
    Standard,
    Elevated,
    Tinted,
    Warning,
    Error,
}

/**
 * Full-screen atmospheric backdrop behind glass panels.
 *
 * Uses two subtle radial ambient orbs (blurred on API 31+ via GPU RenderEffect
 * on the backdrop layer only; smooth radial gradients on API 26-30) so text
 * and scrolling lists keep full frame rate and contrast.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = WifiAdminGlass.colors
    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(56.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(glass.backdropTop, glass.backdropBottom)
                )
            )
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier)
        ) {
            val topRightCenter = Offset(x = size.width * 0.85f, y = size.height * 0.14f)
            val topRightRadius = size.minDimension * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.orbPrimary, Color.Transparent),
                    center = topRightCenter,
                    radius = topRightRadius,
                ),
                radius = topRightRadius,
                center = topRightCenter,
            )

            val midLeftCenter = Offset(x = size.width * 0.12f, y = size.height * 0.46f)
            val midLeftRadius = size.minDimension * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.orbSecondary, Color.Transparent),
                    center = midLeftCenter,
                    radius = midLeftRadius,
                ),
                radius = midLeftRadius,
                center = midLeftCenter,
            )

            val bottomRightCenter = Offset(x = size.width * 0.78f, y = size.height * 0.86f)
            val bottomRightRadius = size.minDimension * 0.68f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.orbPrimary.copy(alpha = glass.orbPrimary.alpha * 0.7f), Color.Transparent),
                    center = bottomRightCenter,
                    radius = bottomRightRadius,
                ),
                radius = bottomRightRadius,
                center = bottomRightCenter,
            )
        }
        content()
    }
}

/**
 * Core Glassmorphism container with translucent fill and a 1 dp vertical
 * specular border. Elevation is declared once via the luminous border.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    tier: GlassTier = GlassTier.Standard,
    shape: Shape = RoundedCornerShape(WifiDims.RadiusCard),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = WifiAdminGlass.colors
    val borderBrush = when (tier) {
        GlassTier.Tinted -> Brush.linearGradient(listOf(glass.tintedBorderTop, glass.tintedBorderBottom))
        GlassTier.Warning -> Brush.linearGradient(listOf(glass.warningBorder, glass.borderBottom))
        GlassTier.Error -> Brush.linearGradient(listOf(glass.errorBorder, glass.borderBottom))
        GlassTier.Standard, GlassTier.Elevated -> Brush.linearGradient(listOf(glass.borderTop, glass.borderBottom))
    }

    val specularSheen = if (glass.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.30f)

    val backgroundModifier = when (tier) {
        GlassTier.Standard -> Modifier.background(
            Brush.linearGradient(
                listOf(
                    glass.standardFill,
                    glass.standardFill.copy(alpha = (glass.standardFill.alpha * 0.84f).coerceAtLeast(0.50f)),
                )
            ),
            shape,
        )
        GlassTier.Elevated -> Modifier.background(
            Brush.linearGradient(
                listOf(
                    glass.elevatedFill,
                    glass.elevatedFill.copy(alpha = (glass.elevatedFill.alpha * 0.88f).coerceAtLeast(0.60f)),
                )
            ),
            shape,
        )
        GlassTier.Tinted -> Modifier.background(
            Brush.linearGradient(listOf(glass.tintedTop, glass.tintedBottom)),
            shape,
        )
        GlassTier.Warning -> Modifier.background(glass.warningFill, shape)
        GlassTier.Error -> Modifier.background(glass.errorFill, shape)
    }

    val interactiveModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .clip(shape)
            .then(backgroundModifier)
            .background(
                Brush.verticalGradient(listOf(specularSheen, Color.Transparent)),
                shape,
            )
            .border(BorderStroke(WifiDims.BorderHairline, borderBrush), shape)
            .then(interactiveModifier),
        content = content,
    )
}

/**
 * Compact glass pill badge for status, gateway host, Wi-Fi standard or counts.
 */
@Composable
fun GlassPill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = WifiAdminGlass.colors.pillFill,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    icon: ImageVector? = null,
    textStyle: TextStyle = MaterialTheme.typography.labelMedium,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(WifiDims.BorderHairline, WifiAdminGlass.colors.borderTop.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = WifiDims.BadgePaddingH,
                vertical = WifiDims.BadgePaddingV,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WifiDims.Space1),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = contentColor,
                )
            }
            Text(
                text = text,
                style = textStyle,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

/**
 * Visual proportional bar for 2.4 GHz vs 5 GHz active device split.
 */
@Composable
fun BandDistributionBar(
    band24Count: Int,
    band5Count: Int,
    modifier: Modifier = Modifier,
) {
    val glass = WifiAdminGlass.colors
    val total = (band24Count + band5Count).coerceAtLeast(1)
    val ratio24 = band24Count.toFloat() / total.toFloat()
    val ratio5 = band5Count.toFloat() / total.toFloat()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(WifiDims.Space2),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (band24Count > 0) {
                Box(
                    modifier = Modifier
                        .weight(ratio24.coerceAtLeast(0.06f))
                        .fillMaxSize()
                        .background(glass.band24, RoundedCornerShape(50))
                )
            }
            if (band5Count > 0) {
                Box(
                    modifier = Modifier
                        .weight(ratio5.coerceAtLeast(0.06f))
                        .fillMaxSize()
                        .background(glass.band5, RoundedCornerShape(50))
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BandLegendItem(label = "2,4 GHz", count = band24Count, dotColor = glass.band24)
            BandLegendItem(label = "5 GHz", count = band5Count, dotColor = glass.band5)
        }
    }
}

@Composable
private fun BandLegendItem(
    label: String,
    count: Int,
    dotColor: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(dotColor, CircleShape)
        )
        Text(
            text = "$label : $count",
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Semi-circular RSSI signal gauge for the local Wi-Fi Diagnostics screen.
 *
 * Maps -90 dBm .. -35 dBm to 0..100% fill and respects system reduced motion.
 */
@Composable
fun SignalGauge(
    rssiDbm: Int?,
    qualityLabel: String,
    modifier: Modifier = Modifier,
) {
    val glass = WifiAdminGlass.colors
    val targetFraction = when {
        rssiDbm == null -> 0f
        else -> ((rssiDbm + 90f) / 55f).coerceIn(0.05f, 1f)
    }
    val durationMs = rememberFadeMillis(240)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
        label = "SignalGaugeFraction",
    )

    val arcColor = when {
        rssiDbm == null -> MaterialTheme.colorScheme.onSurfaceVariant
        rssiDbm >= -65 -> glass.signalGood
        rssiDbm >= -75 -> glass.signalMedium
        else -> glass.signalWeak
    }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Box(
        modifier = modifier
            .size(width = 168.dp, height = 104.dp)
            .semantics(mergeDescendants = true) {
                stateDescription = if (rssiDbm != null) "$rssiDbm dBm, $qualityLabel" else qualityLabel
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 12.dp.toPx()
            val diameter = size.width - strokePx
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)
            val arcSize = Size(diameter, diameter)

            drawArc(
                color = trackColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (animatedFraction > 0f) {
                drawArc(
                    color = arcColor,
                    startAngle = 180f,
                    sweepAngle = 180f * animatedFraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(bottom = WifiDims.Space1),
        ) {
            Text(
                text = rssiDbm?.let { "$it dBm" } ?: "—",
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = qualityLabel,
                style = MaterialTheme.typography.labelMedium,
                color = arcColor,
            )
        }
    }
}

/**
 * Reusable expandable VPN notice card (fixes the previously no-op toggle on
 * Dashboard and Devices).
 */
@Composable
fun VpnNoticeCard(
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    InfoNoticeCard(
        title = "VPN actif détecté",
        body = VPN_MAY_AFFECT_MESSAGE,
        expanded = expanded,
        onToggle = { expanded = !expanded },
        modifier = modifier,
    )
}
