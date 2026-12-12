package dev.wifiadmin.app.ui.diagnostics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.wifiadmin.app.data.LocalNetworkPermissionState
import dev.wifiadmin.app.data.LocalNetworkPermissionStatus
import dev.wifiadmin.app.data.diagnostics.LatencyHealth
import dev.wifiadmin.app.data.diagnostics.LinkSpeedSource
import dev.wifiadmin.app.data.diagnostics.NetworkHealthSummary
import dev.wifiadmin.app.data.diagnostics.RouterLatencyProbeResult
import dev.wifiadmin.app.data.diagnostics.SignalHealth
import dev.wifiadmin.app.data.diagnostics.WeakSignalDevice
import dev.wifiadmin.app.data.diagnostics.WifiLinkInfo
import dev.wifiadmin.app.ui.components.AppTopBar
import dev.wifiadmin.app.ui.components.BandDistributionBar
import dev.wifiadmin.app.ui.components.DetailRow
import dev.wifiadmin.app.ui.components.DeviceIconBadge
import dev.wifiadmin.app.ui.components.GlassBackdrop
import dev.wifiadmin.app.ui.components.GlassPill
import dev.wifiadmin.app.ui.components.GlassSurface
import dev.wifiadmin.app.ui.components.GlassTier
import dev.wifiadmin.app.ui.components.SectionHeader
import dev.wifiadmin.app.ui.components.SignalBars
import dev.wifiadmin.app.ui.components.SignalGauge
import dev.wifiadmin.app.ui.components.deviceCategoryIcon
import dev.wifiadmin.app.ui.components.formatSnapshotDate
import dev.wifiadmin.app.ui.components.rememberFadeMillis
import dev.wifiadmin.app.ui.components.rememberLocalPhoneName
import dev.wifiadmin.app.ui.theme.WifiAdminGlass
import dev.wifiadmin.app.ui.theme.WifiAdminTheme
import dev.wifiadmin.app.ui.theme.WifiDims
import dev.wifiadmin.app.ui.theme.WifiMotion

/**
 * Local Wi-Fi Diagnostics & Network Health screen.
 *
 * 100% local: phone Wi-Fi link gauge & telemetry, on-demand TCP RTT to the
 * LAN router, VPN/gateway status, band health and weak-signal Wi-Fi devices.
 */
@Composable
fun NetworkDiagnosticsScreen(
    viewModel: NetworkDiagnosticsViewModel,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    localNetworkPermissionState: LocalNetworkPermissionState? = null,
    onRequestLocalNetworkPermission: (() -> Unit)? = null,
    onOpenAppSettings: (() -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val subtitle = buildString {
        append(if (state.isNetworkOk) "Wi-Fi local connecté" else "Hors Wi-Fi local")
        state.routerHost?.let { append(" · $it") }
    }

    Column(modifier = modifier.fillMaxSize()) {
        AppTopBar(
            title = "Diagnostic",
            subtitle = subtitle,
            isRefreshing = false,
            isLoadingWithData = false,
            onRefresh = viewModel::refreshLinkInfo,
            onBack = onBack,
            refreshContentDescription = "Actualiser la liaison Wi-Fi",
        )
        NetworkDiagnosticsContent(
            state = state,
            onMeasureLatency = viewModel::measureLatency,
            onCancelLatency = viewModel::cancelLatencyProbe,
            localNetworkPermissionState = localNetworkPermissionState,
            onRequestLocalNetworkPermission = onRequestLocalNetworkPermission,
            onOpenAppSettings = onOpenAppSettings,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
    }
}

@Composable
internal fun NetworkDiagnosticsContent(
    state: NetworkDiagnosticsUiState,
    onMeasureLatency: () -> Unit,
    onCancelLatency: () -> Unit,
    modifier: Modifier = Modifier,
    localNetworkPermissionState: LocalNetworkPermissionState? = null,
    onRequestLocalNetworkPermission: (() -> Unit)? = null,
    onOpenAppSettings: (() -> Unit)? = null,
) {
    val summary = state.healthSummary
    val glass = WifiAdminGlass.colors
    val phoneName = rememberLocalPhoneName()
    val permissionBlocked = localNetworkPermissionState?.blocksLocalNetwork == true

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("diagnostics_list"),
        contentPadding = PaddingValues(
            start = WifiDims.Space4,
            top = WifiDims.Space2,
            end = WifiDims.Space4,
            bottom = WifiDims.FloatingNavBottomInset,
        ),
        verticalArrangement = Arrangement.spacedBy(WifiDims.Space3),
    ) {
        if (permissionBlocked) {
            item(key = "permission-banner") {
                GlassSurface(
                    tier = GlassTier.Error,
                    shape = RoundedCornerShape(WifiDims.RadiusCard),
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(WifiDims.Space4),
                        verticalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                    ) {
                        Text(
                            text = "Autorisation réseau local requise",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Android exige l'accès au réseau local pour mesurer la latence vers le routeur.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (localNetworkPermissionState.status == LocalNetworkPermissionStatus.PermanentlyRefused) {
                            if (onOpenAppSettings != null) {
                                TextButton(
                                    onClick = onOpenAppSettings,
                                    modifier = Modifier.heightIn(min = WifiDims.TouchMin),
                                ) {
                                    Text("Ouvrir les paramètres")
                                }
                            }
                        } else if (onRequestLocalNetworkPermission != null) {
                            Button(
                                onClick = onRequestLocalNetworkPermission,
                                modifier = Modifier.heightIn(min = WifiDims.TouchMin),
                            ) {
                                Text("Autoriser l'accès")
                            }
                        }
                    }
                }
            }
        }

        // 1. Phone Wi-Fi link Hero with visual RSSI gauge
        item(key = "phone-wifi-link") {
            GlassSurface(
                tier = GlassTier.Tinted,
                shape = RoundedCornerShape(WifiDims.RadiusHero),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(WifiDims.Space5),
                    verticalArrangement = Arrangement.spacedBy(WifiDims.Space3),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Liaison Wi-Fi locale",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )
                        GlassPill(
                            text = state.wifiLink?.bandLabel ?: "—",
                            icon = Icons.Default.Wifi,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            iconTint = MaterialTheme.colorScheme.primary,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        SignalGauge(
                            rssiDbm = state.wifiLink?.rssiDbm,
                            qualityLabel = NetworkDiagnosticsPresentation.signalHealthLabel(summary.phoneLinkHealth),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2, Alignment.CenterHorizontally),
                    ) {
                        state.wifiLink?.wifiStandard?.let { std ->
                            GlassPill(text = std, contentColor = MaterialTheme.colorScheme.onSurface)
                        }
                        GlassPill(
                            text = if (state.vpnPresent) "VPN actif" else "Sans VPN",
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    HorizontalDivider(color = glass.divider)

                    DetailRow(
                        label = "Cet appareil",
                        value = phoneName,
                    )
                    DetailRow(
                        label = "Débit liaison (Rx)",
                        value = NetworkDiagnosticsPresentation.formatLinkRate(state.wifiLink),
                    )
                    state.wifiLink?.txLinkSpeedMbps?.let { tx ->
                        DetailRow(label = "Débit liaison (Tx)", value = "$tx Mbps")
                    }
                    DetailRow(
                        label = "Passerelle routeur",
                        value = state.routerHost ?: "Indisponible",
                    )
                }
            }
        }

        // 2. Local router latency card
        item(key = "router-latency") {
            GlassSurface(
                tier = GlassTier.Elevated,
                shape = RoundedCornerShape(WifiDims.RadiusCard),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(WifiDims.Space4),
                    verticalArrangement = Arrangement.spacedBy(WifiDims.Space3),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            modifier = Modifier.size(WifiDims.IconBanner),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Latence locale vers le routeur",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )
                    }

                    val result = state.latencyResult
                    val latencyFadeMs = rememberFadeMillis(WifiMotion.DurationShort)
                    AnimatedContent(
                        targetState = result,
                        transitionSpec = {
                            fadeIn(tween(latencyFadeMs, easing = WifiMotion.DecelerateEasing)) togetherWith
                                fadeOut(tween(latencyFadeMs, easing = WifiMotion.ExitEasing))
                        },
                        label = "LatencyResultTransition",
                    ) { currentResult ->
                        Column(verticalArrangement = Arrangement.spacedBy(WifiDims.Space2)) {
                            if (currentResult != null) {
                                HorizontalDivider(color = glass.divider)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                                ) {
                                    LatencyMetricTile(
                                        label = "Médiane",
                                        value = currentResult.medianMillis?.let { "$it ms" } ?: "—",
                                        modifier = Modifier.weight(1f),
                                    )
                                    LatencyMetricTile(
                                        label = "Gigue",
                                        value = NetworkDiagnosticsPresentation.formatJitter(currentResult.jitterMillis),
                                        modifier = Modifier.weight(1f),
                                    )
                                    LatencyMetricTile(
                                        label = "Sondes",
                                        value = "${currentResult.successfulProbes}/${currentResult.totalProbes}",
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                DetailRow(
                                    label = "Qualité",
                                    value = NetworkDiagnosticsPresentation.latencyHealthLabel(summary.latencyHealth),
                                )
                                DetailRow(
                                    label = "Min / Max",
                                    value = if (currentResult.minMillis != null && currentResult.maxMillis != null) {
                                        "${currentResult.minMillis} ms / ${currentResult.maxMillis} ms"
                                    } else {
                                        "—"
                                    },
                                )
                            } else if (!state.isProbingLatency && state.latencyError == null) {
                                Text(
                                    text = "Aucune mesure effectuée pendant cette session.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    state.latencyError?.let { error ->
                        Text(
                            text = NetworkDiagnosticsPresentation.latencyErrorMessage(error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .semantics { liveRegion = LiveRegionMode.Assertive }
                                .testTag("diagnostics_latency_error"),
                        )
                    }

                    if (state.latencyCancelled) {
                        Text(
                            text = "Mesure annulée.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }

                    AnimatedContent(
                        targetState = state.isProbingLatency,
                        transitionSpec = {
                            fadeIn(tween(latencyFadeMs, easing = WifiMotion.DecelerateEasing)) togetherWith
                                fadeOut(tween(latencyFadeMs, easing = WifiMotion.ExitEasing))
                        },
                        label = "LatencyActionTransition",
                    ) { probing ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (probing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(WifiDims.Space1))
                                Text(
                                    text = "Mesure en cours…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier
                                        .weight(1f)
                                        .semantics { liveRegion = LiveRegionMode.Polite },
                                )
                                OutlinedButton(
                                    onClick = onCancelLatency,
                                    shape = RoundedCornerShape(WifiDims.RadiusMd),
                                    modifier = Modifier
                                        .heightIn(min = WifiDims.TouchMin)
                                        .testTag("diagnostics_cancel_latency"),
                                ) {
                                    Text("Annuler")
                                }
                            } else {
                                Button(
                                    onClick = onMeasureLatency,
                                    enabled = state.isNetworkOk && !permissionBlocked && !state.routerHost.isNullOrBlank(),
                                    shape = RoundedCornerShape(WifiDims.RadiusMd),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = WifiDims.TouchMin)
                                        .testTag("diagnostics_measure_latency"),
                                ) {
                                    Icon(Icons.Default.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(WifiDims.Space2))
                                    Text(if (result == null) "Mesurer la latence" else "Relancer la mesure")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Advisories (when present)
        if (summary.advisories.isNotEmpty()) {
            item(key = "advisories") {
                GlassSurface(
                    tier = GlassTier.Warning,
                    shape = RoundedCornerShape(WifiDims.RadiusCard),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(WifiDims.Space4),
                        verticalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                modifier = Modifier.size(WifiDims.IconBanner),
                                tint = glass.signalMedium,
                            )
                            Text(
                                text = "Points d'attention",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.semantics { heading() },
                            )
                        }
                        summary.advisories.forEach { advisory ->
                            Text(
                                text = "• ${NetworkDiagnosticsPresentation.advisoryMessage(advisory)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // 4. Router Wi-Fi health & band distribution
        item(key = "router-wifi-health") {
            GlassSurface(
                tier = GlassTier.Standard,
                shape = RoundedCornerShape(WifiDims.RadiusCard),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(WifiDims.Space4),
                    verticalArrangement = Arrangement.spacedBy(WifiDims.Space3),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Router,
                            contentDescription = null,
                            modifier = Modifier.size(WifiDims.IconBanner),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Répartition et santé des appareils",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )
                    }
                    val date = formatSnapshotDate(state.lastRefreshMillis)
                    if (date != null) {
                        val mode = if (state.isFromCache) "en cache" else "en direct"
                        Text(
                            text = "Basé sur la lecture du $date ($mode)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BandDistributionBar(
                        band24Count = summary.band24Count,
                        band5Count = summary.band5Count,
                    )
                    HorizontalDivider(color = glass.divider)
                    DetailRow(label = "Appareils Wi-Fi actifs", value = summary.activeWifiCount.toString())
                    DetailRow(label = "Appareils filaires", value = summary.cabledCount.toString())
                    DetailRow(
                        label = "Signal faible (< -75 dBm)",
                        value = summary.weakSignalDevices.size.toString(),
                    )
                }
            }
        }

        // 5. Weak signal devices list
        if (summary.weakSignalDevices.isNotEmpty()) {
            item(key = "weak-devices-header") {
                SectionHeader(
                    title = "Appareils à signal faible",
                    count = summary.weakSignalDevices.size,
                )
            }
            items(
                items = summary.weakSignalDevices,
                key = { "weak-${it.mac}" },
                contentType = { "weak-device" },
            ) { device ->
                WeakSignalDeviceCard(device = device)
            }
        }
    }
}

@Composable
private fun LatencyMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        tier = GlassTier.Standard,
        shape = RoundedCornerShape(WifiDims.RadiusMd),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WifiDims.Space3, vertical = WifiDims.Space2),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WeakSignalDeviceCard(
    device: WeakSignalDevice,
) {
    GlassSurface(
        tier = GlassTier.Standard,
        shape = RoundedCornerShape(WifiDims.RadiusCard),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(WifiDims.Space4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WifiDims.Space3),
        ) {
            DeviceIconBadge(
                icon = deviceCategoryIcon(
                    displayName = device.displayName,
                    originalName = device.routerName,
                ),
                highlighted = false,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(WifiDims.Space1),
            ) {
                Text(
                    text = device.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${NetworkDiagnosticsPresentation.formatBands(device.bands)} · ${device.rssiDbm} dBm",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = WifiAdminGlass.colors.signalWeak,
                )
                if (!device.txRateMbps.isNullOrBlank() || !device.rxRateMbps.isNullOrBlank()) {
                    Text(
                        text = "Tx ${device.txRateMbps ?: "—"} / Rx ${device.rxRateMbps ?: "—"}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SignalBars(rssiDbm = device.rssiDbm)
        }
    }
}

// ---------------------------------------------------------------------------
// Previews — fictional data, clearly labelled as demonstration.
// ---------------------------------------------------------------------------

private val sampleDiagnosticsState = NetworkDiagnosticsUiState(
    wifiLink = WifiLinkInfo(
        linkSpeedMbps = 866,
        rssiDbm = -54,
        frequencyMhz = 5180,
        bandLabel = "5 GHz",
        wifiStandard = "Wi-Fi 6",
        linkSpeedSource = LinkSpeedSource.WIFI_RX,
        txLinkSpeedMbps = 780,
    ),
    routerHost = "192.168.1.1",
    isNetworkOk = true,
    vpnPresent = false,
    latencyResult = RouterLatencyProbeResult(
        host = "192.168.1.1",
        medianMillis = 4,
        minMillis = 3,
        maxMillis = 7,
        jitterMillis = 1.0,
        successfulProbes = 5,
        totalProbes = 5,
        measuredAtMillis = 1_700_000_000_000L,
    ),
    healthSummary = NetworkHealthSummary(
        phoneLinkHealth = SignalHealth.EXCELLENT,
        latencyHealth = LatencyHealth.EXCELLENT,
        activeWifiCount = 6,
        band24Count = 2,
        band5Count = 4,
        cabledCount = 1,
        weakSignalDevices = emptyList(),
        advisories = emptyList(),
    ),
    hasSnapshot = true,
    isFromCache = false,
    lastRefreshMillis = 1_700_000_000_000L,
)

@Preview(showBackground = true, name = "Diagnostic — sombre")
@Composable
private fun DiagnosticsDarkPreview() {
    WifiAdminTheme(darkTheme = true, dynamicColor = false) {
        GlassBackdrop {
            NetworkDiagnosticsContent(
                state = sampleDiagnosticsState,
                onMeasureLatency = {},
                onCancelLatency = {},
            )
        }
    }
}

@Preview(showBackground = true, name = "Diagnostic — clair")
@Composable
private fun DiagnosticsLightPreview() {
    WifiAdminTheme(darkTheme = false, dynamicColor = false) {
        GlassBackdrop {
            NetworkDiagnosticsContent(
                state = sampleDiagnosticsState,
                onMeasureLatency = {},
                onCancelLatency = {},
            )
        }
    }
}
