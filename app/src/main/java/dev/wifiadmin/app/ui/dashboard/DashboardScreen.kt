package dev.wifiadmin.app.ui.dashboard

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.wifiadmin.app.data.LocalNetworkPermissionState
import dev.wifiadmin.app.ui.components.AppTopBar
import dev.wifiadmin.app.ui.components.BandDistributionBar
import dev.wifiadmin.app.ui.components.CachedDataBanner
import dev.wifiadmin.app.ui.components.ErrorState
import dev.wifiadmin.app.ui.components.GlassBackdrop
import dev.wifiadmin.app.ui.components.GlassPill
import dev.wifiadmin.app.ui.components.GlassSurface
import dev.wifiadmin.app.ui.components.GlassTier
import dev.wifiadmin.app.ui.components.InfoNoticeCard
import dev.wifiadmin.app.ui.components.LoadingState
import dev.wifiadmin.app.ui.components.ScreenContent
import dev.wifiadmin.app.ui.components.StaleDataReason
import dev.wifiadmin.app.ui.components.StatCard
import dev.wifiadmin.app.ui.components.VpnNoticeCard
import dev.wifiadmin.app.ui.components.formatSnapshotDate
import dev.wifiadmin.app.ui.theme.WifiAdminGlass
import dev.wifiadmin.app.ui.theme.WifiAdminTheme
import dev.wifiadmin.app.ui.theme.WifiDims
import dev.wifiadmin.router.DevicePresence
import dev.wifiadmin.router.DeviceSignal
import dev.wifiadmin.router.DeviceSnapshot
import dev.wifiadmin.router.RouterDevice
import dev.wifiadmin.router.WifiBand

/**
 * The home dashboard.
 *
 * Presents a clear, single-hero overview of the ZLT router snapshot over
 * [GlassBackdrop]: freshness in the top bar, active device hero card, three
 * quick counters, proportional 2.4 / 5 GHz band distribution, diagnostics
 * shortcut, and collapsible firmware note.
 */
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onSeeActives: (() -> Unit)? = null,
    onOpenDiagnostics: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    localNetworkPermissionState: LocalNetworkPermissionState? = null,
    onRequestLocalNetworkPermission: (() -> Unit)? = null,
    onOpenAppSettings: (() -> Unit)? = null,
    vpnPresent: Boolean = false,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleStartEffect(Unit) {
        viewModel.startPolling()
        onStopOrDispose { viewModel.stopPolling() }
    }

    val subtitle = dashboardSubtitle(state)

    Column(modifier = modifier.fillMaxSize()) {
        AppTopBar(
            title = "Accueil",
            subtitle = subtitle,
            isRefreshing = state.isRefreshing,
            isLoadingWithData = state.isLoading && state.snapshot != null,
            onRefresh = viewModel::refresh,
        )
        ScreenContent(
            isFirstLoad = state.isFirstLoad,
            isFatalError = state.isFatalError,
            onRetry = viewModel::refresh,
            errorMessage = state.errorMessage,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            DashboardContent(
                state = state,
                onSeeActives = onSeeActives,
                onOpenDiagnostics = onOpenDiagnostics,
                localNetworkPermissionState = localNetworkPermissionState,
                onRequestLocalNetworkPermission = onRequestLocalNetworkPermission,
                onOpenAppSettings = onOpenAppSettings,
                vpnPresent = vpnPresent,
            )
        }
    }
}

private fun dashboardSubtitle(state: DashboardUiState): String? {
    val date = formatSnapshotDate(state.lastRefreshMillis) ?: return null
    val mode = if (state.isFromCache) "en cache" else "en direct"
    return "Lecture $date · $mode"
}

/** The body of the dashboard: the counters and the explanations. */
@Composable
internal fun DashboardContent(
    state: DashboardUiState,
    onSeeActives: (() -> Unit)? = null,
    onOpenDiagnostics: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    localNetworkPermissionState: LocalNetworkPermissionState? = null,
    onRequestLocalNetworkPermission: (() -> Unit)? = null,
    onOpenAppSettings: (() -> Unit)? = null,
    vpnPresent: Boolean = false,
) {
    val snapshot = state.snapshot
    val glass = WifiAdminGlass.colors
    var macExpanded by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = WifiDims.Space4,
            top = WifiDims.Space2,
            end = WifiDims.Space4,
            bottom = WifiDims.FloatingNavBottomInset,
        ),
        verticalArrangement = Arrangement.spacedBy(WifiDims.Space3),
    ) {
        if (state.hasStaleData) {
            item(key = "data-freshness", contentType = "banner") {
                state.staleDataReason?.let { reason ->
                    val isPermission = reason == StaleDataReason.PERMISSION_DENIED
                    CachedDataBanner(
                        capturedAtMillis = state.lastRefreshMillis,
                        reason = reason,
                        detail = state.errorMessage,
                        actions = if (isPermission) {
                            {
                                Row(horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2)) {
                                    if (localNetworkPermissionState?.canAskAgain == true &&
                                        onRequestLocalNetworkPermission != null
                                    ) {
                                        Button(
                                            onClick = onRequestLocalNetworkPermission,
                                            modifier = Modifier
                                                .heightIn(min = WifiDims.TouchMin)
                                                .testTag("dashboard_permission_allow"),
                                        ) {
                                            Text("Autoriser l'accès")
                                        }
                                    }
                                    if (onOpenAppSettings != null) {
                                        TextButton(
                                            onClick = onOpenAppSettings,
                                            modifier = Modifier
                                                .heightIn(min = WifiDims.TouchMin)
                                                .testTag("dashboard_permission_settings"),
                                        ) {
                                            Text("Ouvrir les paramètres")
                                        }
                                    }
                                }
                            }
                        } else {
                            null
                        },
                    )
                }
            }
        }

        // Indication prudente VPN (désormais réellement dépliable).
        if (vpnPresent && state.errorMessage != null &&
            state.staleDataReason == StaleDataReason.SYNC_FAILED
        ) {
            item(key = "vpn-hint", contentType = "vpn") {
                VpnNoticeCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_vpn_hint"),
                )
            }
        }

        // Single tinted Glass Hero
        item(key = "hero", contentType = "hero") {
            val total = snapshot?.devices?.size ?: 0
            val active = snapshot?.activeCount ?: 0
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
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (state.isFromCache) "Dernière lecture connue" else "Réseau local",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )
                        GlassPill(
                            text = if (state.isFromCache) "En cache" else "En direct",
                            contentColor = if (state.isFromCache) {
                                glass.signalMedium
                            } else {
                                glass.signalGood
                            },
                            icon = Icons.Default.Wifi,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                    ) {
                        Text(
                            text = active.toString(),
                            style = MaterialTheme.typography.displayLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "actifs sur $total connus",
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }

                    Text(
                        text = when {
                            total == 0 -> "Aucun appareil signalé par le routeur."
                            state.isFromCache -> "Données en cache — actualisées le ${formatSnapshotDate(state.lastRefreshMillis)}."
                            else -> "Dernière lecture : ${formatLastRefresh(state.lastRefreshMillis) ?: "—"}"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (onSeeActives != null && active > 0) {
                        FilledTonalButton(
                            onClick = onSeeActives,
                            shape = RoundedCornerShape(WifiDims.RadiusMd),
                            modifier = Modifier.heightIn(min = WifiDims.TouchMin),
                        ) {
                            Text("Voir les appareils ($active actifs)")
                            Spacer(Modifier.width(WifiDims.Space2))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }

        // Three equal counters
        item(key = "counters", contentType = "counters") {
            val active = snapshot?.activeCount ?: 0
            val cabled = snapshot?.cabledCount ?: 0
            Row(horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2)) {
                StatCard(
                    label = if (state.isFromCache) "Wi-Fi" else "Actifs",
                    value = active.toString(),
                    icon = Icons.Default.Wifi,
                    modifier = Modifier.weight(1f),
                    onClick = onSeeActives,
                )
                StatCard(
                    label = "Filaire",
                    value = cabled.toString(),
                    icon = Icons.Default.Lan,
                    modifier = Modifier.weight(1f),
                    onClick = onSeeActives,
                )
                StatCard(
                    label = "Précédents",
                    value = (snapshot?.staleCount ?: 0).toString(),
                    icon = Icons.Default.History,
                    modifier = Modifier.weight(1f),
                    onClick = onSeeActives,
                )
            }
        }

        // Band distribution with proportional visual bar
        item(key = "bands", contentType = "bands") {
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
                    Text(
                        text = "Associations par bande",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() },
                    )
                    BandDistributionBar(
                        band24Count = state.band24Count,
                        band5Count = state.band5Count,
                    )
                    Text(
                        text = "Un appareil bi-bande est compté dans les deux bandes. La somme des bandes peut donc dépasser le total.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Subtle shortcut to local Wi-Fi Diagnostics (standard tier, no competing hero)
        if (onOpenDiagnostics != null) {
            item(key = "diagnostics", contentType = "shortcut") {
                GlassSurface(
                    tier = GlassTier.Standard,
                    shape = RoundedCornerShape(WifiDims.RadiusCard),
                    onClick = onOpenDiagnostics,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(WifiDims.Space4),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(WifiDims.Space3),
                    ) {
                        Icon(
                            imageVector = Icons.Default.NetworkCheck,
                            contentDescription = null,
                            modifier = Modifier.size(WifiDims.IconMd),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "Diagnostic Wi-Fi & Santé",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Qualité de votre liaison, latence locale et signaux faibles.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Ouvrir le diagnostic",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Transparent firmware limitation note (collapsed by default)
        item(key = "mac-filtering", contentType = "info") {
            InfoNoticeCard(
                title = "Mode lecture seule",
                body = "Ce firmware routeur ne permet pas le filtrage MAC Wi-Fi depuis l'application. " +
                    "WiFi Admin fonctionne donc en lecture seule : il observe les appareils connectés et la qualité du signal " +
                    "sans pouvoir restreindre ou autoriser un accès réseau.",
                expanded = macExpanded,
                onToggle = { macExpanded = !macExpanded },
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Previews — fictional data, clearly labelled as demonstration.
// ---------------------------------------------------------------------------

private val sampleSnapshot = DeviceSnapshot(
    devices = listOf(
        RouterDevice(
            mac = "aa:bb:cc:dd:ee:01",
            ip = "192.168.1.10",
            name = "sample-poste",
            bands = setOf(WifiBand.BAND_2_4_GHZ),
            signal = DeviceSignal(rssiDbm = -58, txRateMbps = "72", rxRateMbps = "65", ssid = null),
            interfaceName = "wl0",
            leaseExpiry = null,
            ipv6 = null,
            presence = DevicePresence.ACTIVE,
        ),
        RouterDevice(
            mac = "aa:bb:cc:dd:ee:02",
            ip = "192.168.1.11",
            name = "sample-telephone",
            bands = setOf(WifiBand.BAND_5_GHZ),
            signal = DeviceSignal(rssiDbm = -47, txRateMbps = "433", rxRateMbps = "390", ssid = null),
            interfaceName = "wl1",
            leaseExpiry = null,
            ipv6 = null,
            presence = DevicePresence.ACTIVE,
        ),
        RouterDevice(
            mac = "aa:bb:cc:dd:ee:03",
            ip = "192.168.1.12",
            name = "",
            bands = emptySet(),
            signal = null,
            interfaceName = "lan",
            leaseExpiry = null,
            ipv6 = null,
            presence = DevicePresence.CABLED,
        ),
        RouterDevice(
            mac = "aa:bb:cc:dd:ee:04",
            ip = "192.168.1.13",
            name = "sample-ordinateur",
            bands = setOf(WifiBand.BAND_2_4_GHZ, WifiBand.BAND_5_GHZ),
            signal = DeviceSignal(rssiDbm = -62, txRateMbps = "144", rxRateMbps = "130", ssid = null),
            interfaceName = "wl0",
            leaseExpiry = null,
            ipv6 = null,
            presence = DevicePresence.ACTIVE,
        ),
    ),
    capturedAtMillis = 1_700_000_000_000L,
)

@Preview(showBackground = true, name = "Dashboard — clair")
@Composable
private fun DashboardContentPreview() {
    WifiAdminTheme(darkTheme = false, dynamicColor = false) {
        GlassBackdrop {
            DashboardContent(
                state = DashboardUiState(
                    isLoading = false,
                    snapshot = sampleSnapshot,
                    lastRefreshMillis = sampleSnapshot.capturedAtMillis,
                    errorMessage = null,
                    isRefreshing = false,
                ),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Preview(showBackground = true, name = "Dashboard — sombre")
@Composable
private fun DashboardDarkPreview() {
    WifiAdminTheme(darkTheme = true, dynamicColor = false) {
        GlassBackdrop {
            DashboardContent(
                state = DashboardUiState(
                    isLoading = false,
                    snapshot = sampleSnapshot,
                    lastRefreshMillis = sampleSnapshot.capturedAtMillis,
                    errorMessage = null,
                    isRefreshing = false,
                ),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Preview(showBackground = true, fontScale = 1.3f, widthDp = 360)
@Composable
private fun DashboardLargeFontPreview() {
    WifiAdminTheme(darkTheme = false, dynamicColor = false) {
        GlassBackdrop {
            DashboardContent(
                state = DashboardUiState(
                    isLoading = false,
                    snapshot = sampleSnapshot,
                    lastRefreshMillis = sampleSnapshot.capturedAtMillis,
                    isFromCache = true,
                    hasSnapshot = true,
                ),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DashboardLoadingPreview() {
    WifiAdminTheme(darkTheme = false, dynamicColor = false) {
        GlassBackdrop {
            LoadingState(
                message = "Connexion au routeur…",
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DashboardErrorPreview() {
    WifiAdminTheme(darkTheme = false, dynamicColor = false) {
        GlassBackdrop {
            ErrorState(
                title = "Lecture impossible",
                message = "Le routeur n'a pas répondu.",
                modifier = Modifier.fillMaxSize(),
                onRetry = {},
            )
        }
    }
}
