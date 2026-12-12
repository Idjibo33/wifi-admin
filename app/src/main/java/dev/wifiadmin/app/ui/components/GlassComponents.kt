package dev.wifiadmin.app.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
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
 * Uses cached radial gradients via [drawWithCache] so there are zero per-frame
 * allocations and no expensive full-screen GPU RenderEffect blur.
 */
@Composable
fun GlassBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = WifiAdminGlass.colors
    Box(modifier = modifier.fillMaxSize()) {
        AtmosphericBackdropLayer(glass = glass)
        content()
    }
}

@Composable
private fun AtmosphericBackdropLayer(glass: dev.wifiadmin.app.ui.theme.GlassColors) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val verticalBg = Brush.verticalGradient(
                    colors = listOf(glass.backdropTop, glass.backdropBottom)
                )
                val topRightCenter = Offset(x = size.width * 0.85f, y = size.height * 0.14f)
                val topRightRadius = size.minDimension * 0.78f
                val topRightBrush = Brush.radialGradient(
                    colors = listOf(glass.orbPrimary, Color.Transparent),
                    center = topRightCenter,
                    radius = topRightRadius,
                )

                val midLeftCenter = Offset(x = size.width * 0.12f, y = size.height * 0.46f)
                val midLeftRadius = size.minDimension * 0.68f
                val midLeftBrush = Brush.radialGradient(
                    colors = listOf(glass.orbSecondary, Color.Transparent),
                    center = midLeftCenter,
                    radius = midLeftRadius,
                )

                val bottomRightCenter = Offset(x = size.width * 0.78f, y = size.height * 0.86f)
                val bottomRightRadius = size.minDimension * 0.74f
                val bottomRightBrush = Brush.radialGradient(
                    colors = listOf(
                        glass.orbPrimary.copy(alpha = glass.orbPrimary.alpha * 0.7f),
                        Color.Transparent,
                    ),
                    center = bottomRightCenter,
                    radius = bottomRightRadius,
                )

                onDrawBehind {
                    drawRect(brush = verticalBg)
                    drawCircle(brush = topRightBrush, radius = topRightRadius, center = topRightCenter)
                    drawCircle(brush = midLeftBrush, radius = midLeftRadius, center = midLeftCenter)
                    drawCircle(brush = bottomRightBrush, radius = bottomRightRadius, center = bottomRightCenter)
                }
            }
    )
}

/**
 * Core Glassmorphism container with cached translucent gradient fill and a 1 dp
 * diagonal specular border.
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
    val borderStroke = remember(glass, tier) {
        val brush = when (tier) {
            GlassTier.Tinted -> Brush.linearGradient(listOf(glass.tintedBorderTop, glass.tintedBorderBottom))
            GlassTier.Warning -> Brush.linearGradient(listOf(glass.warningBorder, glass.borderBottom))
            GlassTier.Error -> Brush.linearGradient(listOf(glass.errorBorder, glass.borderBottom))
            GlassTier.Standard, GlassTier.Elevated -> Brush.linearGradient(listOf(glass.borderTop, glass.borderBottom))
        }
        BorderStroke(WifiDims.BorderHairline, brush)
    }
    val fillBrush = remember(glass, tier) {
        when (tier) {
            GlassTier.Standard -> Brush.linearGradient(
                listOf(
                    glass.standardFill,
                    glass.standardFill.copy(alpha = (glass.standardFill.alpha * 0.84f).coerceAtLeast(0.50f)),
                )
            )
            GlassTier.Elevated -> Brush.linearGradient(
                listOf(
                    glass.elevatedFill,
                    glass.elevatedFill.copy(alpha = (glass.elevatedFill.alpha * 0.88f).coerceAtLeast(0.60f)),
                )
            )
            GlassTier.Tinted -> Brush.linearGradient(listOf(glass.tintedTop, glass.tintedBottom))
            GlassTier.Warning -> Brush.verticalGradient(listOf(glass.warningFill, glass.warningFill))
            GlassTier.Error -> Brush.verticalGradient(listOf(glass.errorFill, glass.errorFill))
        }
    }
    val sheenBrush = remember(glass) {
        val specularSheen = if (glass.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.30f)
        Brush.verticalGradient(listOf(specularSheen, Color.Transparent))
    }

    val interactiveModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .clip(shape)
            .background(fillBrush, shape)
            .background(sheenBrush, shape)
            .border(borderStroke, shape)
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
    iconTint: Color = contentColor,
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
                    tint = iconTint,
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
        rssiDbm >= -67 -> glass.signalGood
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
