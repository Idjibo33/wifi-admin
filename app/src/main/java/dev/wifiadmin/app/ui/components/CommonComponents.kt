package dev.wifiadmin.app.ui.components

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.wifiadmin.app.ui.theme.WifiAdminGlass
import dev.wifiadmin.app.ui.theme.WifiDims

/**
 * The description a screen reader gives of a statistic card.
 *
 * A card that only says "3" says nothing: the label and the value are
 * combined so the counter is announced with its unit.
 */
fun statCardDescription(label: String, value: String): String = "$label : $value"

/**
 * Whether the system animator is enabled.
 *
 * The app respects the Android "reduce animations" setting: when the
 * animator duration scale is 0, every duration becomes 0 and animated
 * items become plain modifiers. No decorative dependency is added.
 */
@Composable
fun rememberAnimationEnabled(): Boolean {
    val context = LocalContext.current
    return remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
}

@Composable
fun rememberFadeMillis(defaultMs: Int = 200): Int {
    val enabled = rememberAnimationEnabled()
    return if (enabled) defaultMs else 0
}

/** Number of filled bars for a signal level (0..4). */
fun signalBarsLevel(rssiDbm: Int?): Int = when {
    rssiDbm == null -> 0
    rssiDbm >= -55 -> 4
    rssiDbm >= -65 -> 3
    rssiDbm >= -75 -> 2
    rssiDbm >= -85 -> 1
    else -> 1
}

/**
 * A compact glass statistic card.
 *
 * @param value the number to show. It comes from the router at runtime; it is
 *   never a constant.
 */
@Composable
fun StatCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    GlassSurface(
        modifier = modifier
            .semantics {
                stateDescription = statCardDescription(label, value)
            },
        tier = if (accent) GlassTier.Tinted else GlassTier.Standard,
        shape = RoundedCornerShape(WifiDims.RadiusCard),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = WifiDims.CardPaddingH,
                vertical = WifiDims.CardPaddingV,
            ),
            verticalArrangement = Arrangement.spacedBy(WifiDims.Space2),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(WifiDims.IconSm),
                    tint = if (accent) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Spacer(Modifier.width(WifiDims.Space2))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** The full-screen loading state. */
@Composable
fun LoadingState(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(WifiDims.Space8)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(WifiDims.Space4),
    ) {
        GlassSurface(
            tier = GlassTier.Elevated,
            shape = RoundedCornerShape(WifiDims.RadiusHero),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = WifiDims.Space6, vertical = WifiDims.Space6),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(WifiDims.Space4),
            ) {
                CircularProgressIndicator(strokeWidth = 3.dp)
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** The full-screen error state, with an optional retry action. */
@Composable
fun ErrorState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    onRetry: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(WifiDims.Space6)
            .semantics { liveRegion = LiveRegionMode.Assertive },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassSurface(
            tier = GlassTier.Error,
            shape = RoundedCornerShape(WifiDims.RadiusHero),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(WifiDims.Space6),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(WifiDims.Space3),
            ) {
                Icon(
                    imageVector = Icons.Default.CloudOff,
                    contentDescription = null,
                    modifier = Modifier.size(WifiDims.IconState),
                    tint = MaterialTheme.colorScheme.error,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (onRetry != null) {
                    OutlinedButton(
                        onClick = onRetry,
                        modifier = Modifier.heightIn(min = WifiDims.TouchMin),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(WifiDims.Space2))
                        Text("Réessayer")
                    }
                }
            }
        }
    }
}

/** The empty state, used when the router reports no device or no match. */
@Composable
fun EmptyState(
    message: String,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(WifiDims.Space4)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        GlassSurface(
            tier = GlassTier.Standard,
            shape = RoundedCornerShape(WifiDims.RadiusCard),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(WifiDims.Space6),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(WifiDims.Space3),
            ) {
                Icon(
                    imageVector = Icons.Default.Devices,
                    contentDescription = null,
                    modifier = Modifier.size(WifiDims.IconState),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                action?.invoke()
            }
        }
    }
}

/**
 * The banner shown when the data on screen is not a fresh, complete read.
 */
@Composable
fun CachedDataBanner(
    capturedAtMillis: Long?,
    reason: StaleDataReason,
    detail: String? = null,
    modifier: Modifier = Modifier,
    actions: @Composable (() -> Unit)? = null,
) {
    val message = staleDataMessage(reason, capturedAtMillis)
    val tier = if (reason == StaleDataReason.PERMISSION_DENIED) GlassTier.Error else GlassTier.Warning
    val iconTint = if (reason == StaleDataReason.PERMISSION_DENIED) {
        MaterialTheme.colorScheme.error
    } else {
        WifiAdminGlass.colors.signalMedium
    }

    GlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        tier = tier,
        shape = RoundedCornerShape(WifiDims.RadiusMd),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = WifiDims.Space4, vertical = WifiDims.CardPaddingV),
            horizontalArrangement = Arrangement.spacedBy(WifiDims.Space3),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                modifier = Modifier.size(WifiDims.IconBanner),
                tint = iconTint,
            )
            Column(verticalArrangement = Arrangement.spacedBy(WifiDims.Space1)) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (detail != null && reason != StaleDataReason.NETWORK_CHANGED &&
                    reason != StaleDataReason.PERMISSION_DENIED
                ) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (actions != null) {
                    actions()
                }
            }
        }
    }
}

/** A label/value row used in detail sheets and technical cards. */
@Composable
fun DetailRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = WifiDims.Space2),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f),
        )
        Spacer(Modifier.width(WifiDims.Space3))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.55f),
        )
    }
}

/**
 * Unified transparent top bar over [GlassBackdrop].
 *
 * Used across every top-level screen (Dashboard, Devices, Diagnostics, Settings)
 * so headers share one typographic hierarchy, status-bar inset handling, and
 * refresh affordance.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(
    title: String,
    subtitle: String?,
    isRefreshing: Boolean,
    isLoadingWithData: Boolean,
    onRefresh: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    refreshContentDescription: String = "Actualiser",
    hazeState: HazeState? = null,
) {
    val glass = WifiAdminGlass.colors
    val activeHaze = hazeState ?: LocalHazeState.current
    val blurModifier = if (activeHaze != null) {
        Modifier.hazeEffect(
            state = activeHaze,
            style = HazeStyle(
                backgroundColor = glass.navBarFill,
                tint = HazeTint(glass.navBarFill.copy(alpha = if (glass.isDark) 0.52f else 0.58f)),
                blurRadius = 20.dp,
            ),
        )
    } else {
        Modifier
    }
    Column(modifier = modifier.then(blurModifier)) {
        TopAppBar(
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = if (activeHaze != null) Color.Transparent else glass.navBarFill,
                scrolledContainerColor = if (activeHaze != null) Color.Transparent else glass.navBarFill,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                actionIconContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
            ),
            navigationIcon = {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.heightIn(min = WifiDims.TouchMin),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Retour",
                        )
                    }
                }
            },
            title = {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            },
            actions = {
                if (onRefresh != null) {
                    val busy = isRefreshing || isLoadingWithData
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.padding(end = WifiDims.Space2),
                    ) {
                        IconButton(
                            onClick = onRefresh,
                            enabled = !busy,
                            modifier = Modifier
                                .heightIn(min = WifiDims.TouchMin)
                                .semantics {
                                    contentDescription = if (busy) "Actualisation en cours" else refreshContentDescription
                                },
                        ) {
                            if (busy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                )
                            }
                        }
                    }
                }
            },
        )
        HorizontalDivider(color = glass.divider)
    }
}

/**
 * Shared screen body: fade between loading, error and content.
 */
@Composable
fun ScreenContent(
    isFirstLoad: Boolean,
    isFatalError: Boolean,
    onRetry: () -> Unit,
    errorMessage: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val fadeMillis = rememberFadeMillis()
    val stateKey = when {
        isFirstLoad -> "loading"
        isFatalError -> "error"
        else -> "content"
    }
    AnimatedContent(
        targetState = stateKey,
        modifier = modifier,
        transitionSpec = {
            fadeIn(animationSpec = tween(fadeMillis)) togetherWith fadeOut(animationSpec = tween(fadeMillis))
        },
        label = "ScreenContent"
    ) { key ->
        when (key) {
            "loading" -> LoadingState(message = "Connexion au routeur…", modifier = Modifier.fillMaxWidth())
            "error" -> ErrorState(
                title = "Lecture impossible",
                message = errorMessage ?: "Le routeur n'a pas répondu.",
                modifier = Modifier.fillMaxWidth(),
                onRetry = onRetry
            )
            else -> content()
        }
    }
}

/** A section title with its item count in a glass pill, announced as a heading. */
@Composable
fun SectionHeader(
    title: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = WifiDims.Space3, bottom = WifiDims.Space1)
            .semantics { heading() },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        GlassPill(
            text = count.toString(),
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            textStyle = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        )
    }
}

/**
 * Four-bar signal visualisation.
 */
@Composable
fun SignalBars(
    rssiDbm: Int?,
    modifier: Modifier = Modifier
) {
    val level = signalBarsLevel(rssiDbm)
    val glass = WifiAdminGlass.colors
    val active = when {
        rssiDbm == null -> MaterialTheme.colorScheme.primary
        rssiDbm >= -67 -> glass.signalGood
        rssiDbm >= -75 -> glass.signalMedium
        else -> glass.signalWeak
    }
    val inactive = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(
        modifier = modifier.semantics {
            stateDescription = signalQualityLabel(rssiDbm)
        },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        repeat(4) { index ->
            val filled = index < level
            Surface(
                modifier = Modifier
                    .size(width = 4.dp, height = (5 + index * 3).dp),
                shape = RoundedCornerShape(2.dp),
                color = if (filled) active else inactive
            ) {}
        }
    }
}

/** A frosted glass notice banner whose detail can be expanded. */
@Composable
fun InfoNoticeCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val fadeMs = rememberFadeMillis(200)
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        tier = GlassTier.Standard,
        shape = RoundedCornerShape(WifiDims.RadiusCard),
    ) {
        Column(modifier = Modifier.padding(WifiDims.Space4)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    modifier = Modifier.size(WifiDims.IconBanner),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = onToggle,
                    modifier = Modifier.heightIn(min = WifiDims.TouchMin),
                ) {
                    Text(if (expanded) "Réduire" else "Savoir plus")
                }
            }
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn(tween(fadeMs)) + expandVertically(tween(fadeMs)),
                exit = fadeOut(tween(fadeMs)) + shrinkVertically(tween(fadeMs)),
            ) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = WifiDims.Space3),
                )
            }
        }
    }
}
