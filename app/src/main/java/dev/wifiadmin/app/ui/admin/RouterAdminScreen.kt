package dev.wifiadmin.app.ui.admin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CellTower
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NetworkPing
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.wifiadmin.app.ui.components.AppTopBar
import dev.wifiadmin.app.ui.components.GlassPill
import dev.wifiadmin.app.ui.components.GlassSurface
import dev.wifiadmin.app.ui.components.GlassTier
import dev.wifiadmin.app.ui.theme.WifiDims
import dev.wifiadmin.router.control.WifiBand
import dev.wifiadmin.router.control.WifiBandUpdate
import dev.wifiadmin.router.telemetry.WifiRadioBandConfig

@Composable
fun RouterAdminScreen(
    viewModel: RouterAdminViewModel,
    onOpenDiagnostics: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showRebootConfirm by remember { mutableStateOf(false) }
    var editingBand by remember { mutableStateOf<Pair<WifiBand, WifiRadioBandConfig>?>(null) }
    var showPasswords by remember { mutableStateOf(false) }
    var diagTarget by remember { mutableStateOf("8.8.8.8") }

    LaunchedEffect(Unit) {
        viewModel.refreshAll()
    }

    val subtitle = buildString {
        val hw = state.cellularHardware
        if (hw != null && hw.iduType.isNotBlank()) {
            append(hw.iduType)
        } else {
            append("Passerelle ZLT")
        }
        if (hw != null && hw.networkType.isNotBlank()) {
            append(" • ")
            append(hw.networkType)
        }
    }

    val topBarInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 72.dp
    val topBarHaze = remember { HazeState() }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(topBarHaze),
            contentPadding = PaddingValues(
                start = WifiDims.Space4,
                end = WifiDims.Space4,
                top = topBarInset,
                bottom = WifiDims.FloatingNavBottomInset,
            ),
            verticalArrangement = Arrangement.spacedBy(WifiDims.Space4),
        ) {
            state.statusMessage?.let { msg ->
                item {
                    GlassSurface(tier = GlassTier.Tinted, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = msg,
                            modifier = Modifier.padding(WifiDims.CardPaddingH),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            state.errorMessage?.let { err ->
                item {
                    GlassSurface(tier = GlassTier.Error, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = err,
                            modifier = Modifier.padding(WifiDims.CardPaddingH),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            // 1. Hero WAN & 5G/4G overview (GlassTier.Tinted)
            item {
                WanCellularHeroCard(state = state)
            }

            // 2. Compact 3-column hardware strip (CPU / Temp / RAM)
            state.cellularHardware?.let { hw ->
                item {
                    HardwareStrip(
                        cpu = hw.cpuUsagePercent?.let { "%.0f%%".format(it) } ?: "—",
                        temp = hw.temperature.ifBlank { "—" }.let { if (it == "—") it else "$it°C" },
                        memory = hw.memoryUsage.ifBlank { "—" },
                    )
                }
            }

            // 3. Wi-Fi 2.4 & 5 GHz section
            item {
                WifiRadiosSection(
                    state = state,
                    showPasswords = showPasswords,
                    onTogglePasswords = { showPasswords = !showPasswords },
                    onEdit = { band, config -> editingBand = band to config },
                )
            }

            // 4. Router Ping + Local Wi-Fi Diagnostics shortcut
            item {
                RouterDiagnosticsCard(
                    target = diagTarget,
                    onTargetChange = { diagTarget = it },
                    isPingRunning = state.isPingRunning,
                    output = state.pingOutput,
                    onTogglePing = {
                        if (state.isPingRunning) viewModel.stopPing() else viewModel.runPing(diagTarget)
                    },
                    onOpenDiagnostics = onOpenDiagnostics,
                )
            }

            // 5. System action strip (Reboot)
            item {
                GlassSurface(
                    tier = GlassTier.Standard,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = WifiDims.CardPaddingH, vertical = WifiDims.Space3),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Redémarrer le routeur",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Coupure Wi-Fi estimée : 1 à 2 min",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(WifiDims.Space3))
                        FilledTonalButton(
                            onClick = { showRebootConfirm = true },
                            enabled = !state.isRebooting,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            if (state.isRebooting) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.RestartAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Redémarrer")
                            }
                        }
                    }
                }
            }
        }

        AppTopBar(
            title = "Routeur",
            subtitle = subtitle,
            isRefreshing = state.isLoading,
            isLoadingWithData = state.isLoading && state.cellularHardware != null,
            onRefresh = viewModel::refreshAll,
            hazeState = topBarHaze,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }

    if (showRebootConfirm) {
        AlertDialog(
            onDismissRequest = { showRebootConfirm = false },
            title = { Text("Redémarrer le routeur ?") },
            text = { Text("Tous les appareils perdront l'accès Wi-Fi et Internet pendant 1 à 2 minutes.") },
            confirmButton = {
                Button(
                    onClick = {
                        showRebootConfirm = false
                        viewModel.rebootRouter()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Redémarrer") }
            },
            dismissButton = {
                TextButton(onClick = { showRebootConfirm = false }) { Text("Annuler") }
            },
        )
    }

    editingBand?.let { (band, current) ->
        WifiEditDialog(
            band = band,
            current = current,
            onDismiss = { editingBand = null },
            onSave = { update ->
                editingBand = null
                viewModel.updateWifiBand(band, update)
            },
        )
    }
    }
}

@Composable
private fun WanCellularHeroCard(
    state: RouterAdminUiState,
) {
    val hw = state.cellularHardware
    val flow = state.wanFlow

    GlassSurface(tier = GlassTier.Tinted, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(WifiDims.CardPaddingH),
            verticalArrangement = Arrangement.spacedBy(WifiDims.Space3),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CellTower,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = hw?.operator?.ifBlank { "Liaison WAN" } ?: "Liaison WAN",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (hw != null && hw.networkType.isNotBlank()) {
                    GlassPill(text = hw.networkType)
                }
            }

            // Key throughput & monthly data row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(WifiDims.Space3),
            ) {
                MetricBlock(
                    label = "Réception",
                    value = state.throughput?.let { "%.1f Mbps".format(it.downloadMbps) }
                        ?: flow?.downloadFlow?.ifBlank { "—" }
                        ?: "—",
                    icon = Icons.Outlined.ArrowDownward,
                    modifier = Modifier.weight(1f),
                )
                MetricBlock(
                    label = "Émission",
                    value = state.throughput?.let { "%.1f Mbps".format(it.uploadMbps) }
                        ?: flow?.uploadFlow?.ifBlank { "—" }
                        ?: "—",
                    icon = Icons.Outlined.ArrowUpward,
                    modifier = Modifier.weight(1f),
                )
                MetricBlock(
                    label = "Mois",
                    value = flow?.monthlyTotalFlow?.ifBlank { "—" } ?: "—",
                    icon = null,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MetricBlock(
    label: String,
    value: String,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun HardwareStrip(
    cpu: String,
    temp: String,
    memory: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
    ) {
        HardwareMiniTile(
            label = "CPU",
            value = cpu,
            icon = Icons.Outlined.Memory,
            modifier = Modifier.weight(1f),
        )
        HardwareMiniTile(
            label = "Temp.",
            value = temp,
            icon = Icons.Outlined.Thermostat,
            modifier = Modifier.weight(1f),
        )
        HardwareMiniTile(
            label = "Mémoire",
            value = memory,
            icon = Icons.Outlined.Memory,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HardwareMiniTile(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    GlassSurface(tier = GlassTier.Standard, modifier = modifier) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WifiRadiosSection(
    state: RouterAdminUiState,
    showPasswords: Boolean,
    onTogglePasswords: () -> Unit,
    onEdit: (WifiBand, WifiRadioBandConfig) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(WifiDims.Space2)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Réseaux Wi-Fi",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(onClick = onTogglePasswords) {
                Icon(
                    imageVector = if (showPasswords) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (showPasswords) "Masquer" else "Afficher clés")
            }
        }

        val radios = state.wifiRadios
        if (radios == null) {
            GlassSurface(tier = GlassTier.Standard, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Configuration Wi-Fi en attente de lecture.",
                    modifier = Modifier.padding(WifiDims.CardPaddingH),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            WifiBandTile(
                bandLabel = "2,4 GHz",
                config = radios.band24g,
                showPassword = showPasswords,
                onEdit = { onEdit(WifiBand.BAND_24G, radios.band24g) },
            )
            WifiBandTile(
                bandLabel = "5 GHz",
                config = radios.band5g,
                showPassword = showPasswords,
                onEdit = { onEdit(WifiBand.BAND_5G, radios.band5g) },
            )
        }
    }
}

@Composable
private fun WifiBandTile(
    bandLabel: String,
    config: WifiRadioBandConfig,
    showPassword: Boolean,
    onEdit: () -> Unit,
) {
    GlassSurface(tier = GlassTier.Elevated, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(WifiDims.CardPaddingH),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Wifi,
                        contentDescription = null,
                        tint = if (config.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = config.ssid.ifBlank { "(SSID vide)" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$bandLabel • Canal ${config.channel.ifBlank { "Auto" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    GlassPill(
                        text = if (config.enabled) "Actif" else "Coupé",
                        contentColor = if (config.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Modifier $bandLabel",
                        )
                    }
                }
            }

            DetailLine(
                label = "Clé Wi-Fi",
                value = if (showPassword) config.password.ifBlank { "(aucune)" } else "••••••••••••",
                monospace = showPassword,
            )
        }
    }
}

@Composable
private fun RouterDiagnosticsCard(
    target: String,
    onTargetChange: (String) -> Unit,
    isPingRunning: Boolean,
    output: String,
    onTogglePing: () -> Unit,
    onOpenDiagnostics: (() -> Unit)?,
) {
    GlassSurface(tier = GlassTier.Standard, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(WifiDims.CardPaddingH),
            verticalArrangement = Arrangement.spacedBy(WifiDims.Space3),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.NetworkPing,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Diagnostic réseau",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            OutlinedTextField(
                value = target,
                onValueChange = onTargetChange,
                label = { Text("Hôte ou IP cible (Ping)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
            ) {
                Button(
                    onClick = onTogglePing,
                    enabled = target.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text(if (isPingRunning) "Arrêter Ping" else "Ping routeur")
                }
                if (onOpenDiagnostics != null) {
                    OutlinedButton(
                        onClick = onOpenDiagnostics,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Santé Wi-Fi")
                    }
                }
            }

            AnimatedVisibility(visible = output.isNotBlank()) {
                Text(
                    text = output,
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DetailLine(
    label: String,
    value: String,
    monospace: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun WifiEditDialog(
    band: WifiBand,
    current: WifiRadioBandConfig,
    onDismiss: () -> Unit,
    onSave: (WifiBandUpdate) -> Unit,
) {
    var ssid by remember(band, current) { mutableStateOf(current.ssid) }
    var password by remember(band, current) { mutableStateOf(current.password) }
    var enabled by remember(band, current) { mutableStateOf(current.enabled) }
    var broadcast by remember(band, current) { mutableStateOf(current.broadcastSsid) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modifier Wi-Fi ${band.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bande activée", modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Diffuser le SSID", modifier = Modifier.weight(1f))
                    Switch(checked = broadcast, onCheckedChange = { broadcast = it })
                }
                OutlinedTextField(
                    value = ssid,
                    onValueChange = { ssid = it },
                    label = { Text("Nom du réseau (SSID)") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Mot de passe Wi-Fi") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    WifiBandUpdate(
                        enabled = enabled,
                        broadcastSsid = broadcast,
                        ssid = ssid,
                        password = password,
                    )
                )
            }) { Text("Enregistrer") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        },
    )
}
