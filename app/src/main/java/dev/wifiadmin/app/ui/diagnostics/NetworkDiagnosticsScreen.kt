package dev.wifiadmin.app.ui.diagnostics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.wifiadmin.app.data.LocalNetworkPermissionState
import dev.wifiadmin.app.data.LocalNetworkPermissionStatus
import dev.wifiadmin.app.data.diagnostics.WeakSignalDevice
import dev.wifiadmin.app.ui.components.DetailRow
import dev.wifiadmin.app.ui.components.SectionHeader
import dev.wifiadmin.app.ui.components.SignalBars
import dev.wifiadmin.app.ui.components.formatSnapshotDate
import dev.wifiadmin.app.ui.theme.WifiDims

/**
 * Local Wi-Fi Diagnostics & Network Health screen.
 *
 * 100% local: phone Wi-Fi link info, on-demand TCP RTT to the LAN router,
 * VPN/gateway status, and weak-signal Wi-Fi devices reported by the router.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetworkDiagnosticsScreen(
    viewModel: NetworkDiagnosticsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    localNetworkPermissionState: LocalNetworkPermissionState? = null,
    onRequestLocalNetworkPermission: (() -> Unit)? = null,
    onOpenAppSettings: (() -> Unit)? = null,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Diagnostic Wi-Fi & Santé") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Retour",
                        )
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::refreshLinkInfo) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Actualiser la liaison Wi-Fi",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        NetworkDiagnosticsContent(
            state = state,
            onMeasureLatency = viewModel::measureLatency,
            onCancelLatency = viewModel::cancelLatencyProbe,
            localNetworkPermissionState = localNetworkPermissionState,
            onRequestLocalNetworkPermission = onRequestLocalNetworkPermission,
            onOpenAppSettings = onOpenAppSettings,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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
    val permissionBlocked = localNetworkPermissionState?.blocksLocalNetwork == true

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("diagnostics_list"),
        contentPadding = PaddingValues(WifiDims.Space4),
        verticalArrangement = Arrangement.spacedBy(WifiDims.Space3),
    ) {
        if (permissionBlocked) {
            item(key = "permission-banner") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                    ),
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
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Text(
                            text = "Android exige l'accès au réseau local pour mesurer la latence vers le routeur.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        if (localNetworkPermissionState.status == LocalNetworkPermissionStatus.PermanentlyRefused) {
                            if (onOpenAppSettings != null) {
                                OutlinedButton(onClick = onOpenAppSettings) {
                                    Text("Ouvrir les réglages")
                                }
                            }
                        } else if (onRequestLocalNetworkPermission != null) {
                            Button(onClick = onRequestLocalNetworkPermission) {
                                Text("Autoriser l'accès")
                            }
                        }
                    }
                }
            }
        }

        // 1. Phone Wi-Fi link card
        item(key = "phone-wifi-link") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(WifiDims.Space4),
                    verticalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Liaison Wi-Fi de cet appareil",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        SignalBars(rssiDbm = state.wifiLink?.rssiDbm)
                    }
                    HorizontalDivider()
                    DetailRow(
                        label = "État Wi-Fi",
                        value = if (state.isNetworkOk) "Connecté au Wi-Fi local" else "Hors Wi-Fi local",
                    )
                    DetailRow(
                        label = "Qualité du signal",
                        value = buildString {
                            append(NetworkDiagnosticsPresentation.signalHealthLabel(summary.phoneLinkHealth))
                            state.wifiLink?.rssiDbm?.let { append(" ($it dBm)") }
                        },
                    )
                    DetailRow(
                        label = "Bande",
                        value = state.wifiLink?.bandLabel ?: "Indisponible",
                    )
                    DetailRow(
                        label = "Norme Wi-Fi",
                        value = state.wifiLink?.wifiStandard ?: "Indisponible",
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
                    DetailRow(
                        label = "VPN détecté",
                        value = if (state.vpnPresent) "Actif" else "Non",
                    )
                }
            }
        }

        // 2. Local router latency card
        item(key = "router-latency") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(WifiDims.Space4),
                    verticalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                ) {
                    Text(
                        text = "Latence locale vers le routeur",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Mesure locale (5 sondes TCP vers la passerelle) sans aucun serveur externe.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider()

                    val result = state.latencyResult
                    if (result != null) {
                        DetailRow(
                            label = "Qualité",
                            value = NetworkDiagnosticsPresentation.latencyHealthLabel(summary.latencyHealth),
                        )
                        DetailRow(
                            label = "Latence médiane",
                            value = result.medianMillis?.let { "$it ms" } ?: "—",
                        )
                        DetailRow(
                            label = "Min / Max",
                            value = if (result.minMillis != null && result.maxMillis != null) {
                                "${result.minMillis} ms / ${result.maxMillis} ms"
                            } else {
                                "—"
                            },
                        )
                        DetailRow(
                            label = "Gigue (jitter)",
                            value = NetworkDiagnosticsPresentation.formatJitter(result.jitterMillis),
                        )
                        DetailRow(
                            label = "Sondes réussies",
                            value = "${result.successfulProbes} / ${result.totalProbes}",
                        )
                    } else if (!state.isProbingLatency && state.latencyError == null) {
                        Text(
                            text = "Aucune mesure effectuée pendant cette session.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    state.latencyError?.let { error ->
                        Text(
                            text = NetworkDiagnosticsPresentation.latencyErrorMessage(error),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("diagnostics_latency_error"),
                        )
                    }

                    if (state.latencyCancelled) {
                        Text(
                            text = "Mesure annulée.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.isProbingLatency) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(WifiDims.Space1))
                            Text(
                                text = "Mesure en cours…",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = onCancelLatency,
                                modifier = Modifier.testTag("diagnostics_cancel_latency"),
                            ) {
                                Text("Annuler")
                            }
                        } else {
                            Button(
                                onClick = onMeasureLatency,
                                enabled = state.isNetworkOk && !permissionBlocked && !state.routerHost.isNullOrBlank(),
                                modifier = Modifier.testTag("diagnostics_measure_latency"),
                            ) {
                                Text(if (result == null) "Mesurer la latence" else "Relancer la mesure")
                            }
                        }
                    }
                }
            }
        }

        // 3. Advisories (when present)
        if (summary.advisories.isNotEmpty()) {
            item(key = "advisories") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(WifiDims.Space4),
                        verticalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                    ) {
                        Text(
                            text = "Points d'attention",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        summary.advisories.forEach { advisory ->
                            Text(
                                text = "• ${NetworkDiagnosticsPresentation.advisoryMessage(advisory)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }
        }

        // 4. Router Wi-Fi health & band distribution
        item(key = "router-wifi-health") {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(WifiDims.Space4),
                    verticalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                ) {
                    Text(
                        text = "Répartition et santé des appareils",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    val date = formatSnapshotDate(state.lastRefreshMillis)
                    if (date != null) {
                        val mode = if (state.isFromCache) "en cache" else "en direct"
                        Text(
                            text = "Basé sur la lecture du $date ($mode)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider()
                    DetailRow(label = "Appareils Wi-Fi actifs", value = summary.activeWifiCount.toString())
                    DetailRow(label = "Bande 2,4 GHz", value = summary.band24Count.toString())
                    DetailRow(label = "Bande 5 GHz", value = summary.band5Count.toString())
                    DetailRow(label = "Appareils filaires", value = summary.cabledCount.toString())
                    DetailRow(
                        label = "Appareils à signal faible (< -75 dBm)",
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
                key = { "weak-${it.mac}-${it.rssiDbm}" },
            ) { device ->
                WeakSignalDeviceCard(device = device)
            }
        } else if (state.hasSnapshot) {
            item(key = "no-weak-devices") {
                Text(
                    text = "Aucun appareil Wi-Fi actif n'est en signal faible (< -75 dBm).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = WifiDims.Space1),
                )
            }
        }
    }
}

@Composable
private fun WeakSignalDeviceCard(device: WeakSignalDevice) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(WifiDims.Space4),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(WifiDims.Space1),
            ) {
                Text(
                    text = device.displayName,
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    text = "${NetworkDiagnosticsPresentation.formatBands(device.bands)} · ${device.rssiDbm} dBm",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                if (!device.txRateMbps.isNullOrBlank() || !device.rxRateMbps.isNullOrBlank()) {
                    Text(
                        text = "Tx ${device.txRateMbps ?: "—"} / Rx ${device.rxRateMbps ?: "—"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SignalBars(rssiDbm = device.rssiDbm)
        }
    }
}
