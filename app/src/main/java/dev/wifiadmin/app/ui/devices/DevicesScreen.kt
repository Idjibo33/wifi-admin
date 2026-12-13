package dev.wifiadmin.app.ui.devices

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.wifiadmin.app.data.LocalNetworkPermissionState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.wifiadmin.app.ui.components.AppTopBar
import dev.wifiadmin.app.ui.components.CachedDataBanner
import dev.wifiadmin.app.ui.components.DetailRow
import dev.wifiadmin.app.ui.components.DeviceIconBadge
import dev.wifiadmin.app.ui.components.EmptyState
import dev.wifiadmin.app.ui.components.GlassBackdrop
import dev.wifiadmin.app.ui.components.GlassSurface
import dev.wifiadmin.app.ui.components.GlassTier
import dev.wifiadmin.app.ui.components.NEVER_SEEN_MESSAGE
import dev.wifiadmin.app.ui.components.ScreenContent
import dev.wifiadmin.app.ui.components.SectionHeader
import dev.wifiadmin.app.ui.components.SignalBars
import dev.wifiadmin.app.ui.components.StaleDataReason
import dev.wifiadmin.app.ui.components.VpnNoticeCard
import dev.wifiadmin.app.ui.components.badgeColor
import dev.wifiadmin.app.ui.components.cachedBadgeColor
import dev.wifiadmin.app.ui.components.cachedLabel
import dev.wifiadmin.app.ui.components.deviceCategoryIcon
import dev.wifiadmin.app.ui.components.deviceEmptyMessage
import dev.wifiadmin.app.ui.components.formatLastSeen
import dev.wifiadmin.app.ui.components.formatSnapshotDate
import dev.wifiadmin.app.ui.components.label
import dev.wifiadmin.app.ui.components.rememberAnimationEnabled
import dev.wifiadmin.app.ui.components.rememberFadeMillis
import dev.wifiadmin.app.ui.components.signalQualityLabel
import dev.wifiadmin.app.ui.theme.WifiAdminGlass
import dev.wifiadmin.app.ui.theme.WifiAdminTheme
import dev.wifiadmin.app.ui.theme.WifiDims
import dev.wifiadmin.app.ui.theme.WifiMotion
import dev.wifiadmin.router.DevicePresence
import dev.wifiadmin.router.DeviceSignal
import dev.wifiadmin.router.RouterDevice
import dev.wifiadmin.router.WifiBand

/**
 * The device list.
 *
 * Filtering and sorting are purely local and never trigger a router read.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesScreen(
    viewModel: DevicesViewModel,
    modifier: Modifier = Modifier,
    localNetworkPermissionState: LocalNetworkPermissionState? = null,
    onRequestLocalNetworkPermission: (() -> Unit)? = null,
    onOpenAppSettings: (() -> Unit)? = null,
    vpnPresent: Boolean = false,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedRow by remember { mutableStateOf<DeviceRow?>(null) }
    var renamingRow by remember { mutableStateOf<DeviceRow?>(null) }

    LifecycleStartEffect(Unit) {
        viewModel.startPolling()
        onStopOrDispose { viewModel.stopPolling() }
    }

    val subtitle = devicesSubtitle(state)
    val topBarInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 72.dp
    val topBarHaze = remember { HazeState() }

    Box(modifier = modifier.fillMaxSize()) {
        ScreenContent(
            isFirstLoad = state.isFirstLoad,
            isFatalError = state.isFatalError,
            onRetry = viewModel::refresh,
            errorMessage = state.errorMessage,
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(topBarHaze)
                .padding(top = topBarInset),
        ) {
            DeviceList(
                state = state,
                onQueryChange = viewModel::setQuery,
                onFilterChange = viewModel::setFilter,
                onSortChange = viewModel::setSort,
                onDeviceClick = { selectedRow = it },
                onRenameClick = { renamingRow = it },
                localNetworkPermissionState = localNetworkPermissionState,
                onRequestLocalNetworkPermission = onRequestLocalNetworkPermission,
                onOpenAppSettings = onOpenAppSettings,
                vpnPresent = vpnPresent,
            )
        }
        AppTopBar(
            title = "Appareils",
            subtitle = subtitle,
            isRefreshing = false,
            isLoadingWithData = state.isLoading && state.devices.isNotEmpty(),
            onRefresh = viewModel::refresh,
            hazeState = topBarHaze,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }

    // Resolve the latest version of the selected row from state so removing or
    // editing an alias refreshes the open detail sheet immediately.
    val row = selectedRow?.let { current ->
        state.rows.firstOrNull { it.key != null && it.key == current.key } ?: current
    }
    if (row != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedRow = null },
            sheetState = sheetState,
            modifier = Modifier.statusBarsPadding(),
            contentWindowInsets = { WindowInsets(0) },
            shape = RoundedCornerShape(topStart = WifiDims.RadiusHero, topEnd = WifiDims.RadiusHero),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            DeviceDetailSheet(
                row = row,
                cached = state.isFromCache,
                capturedAtMillis = state.lastRefreshMillis,
                onRename = {
                    selectedRow = null
                    renamingRow = row
                },
                onRemoveName = {
                    row.key?.let { viewModel.clearDeviceName(it) }
                },
            )
        }
    }

    val renaming = renamingRow
    if (renaming != null) {
        RenameDeviceDialog(
            initialName = renaming.metadata?.customName,
            originalName = renaming.originalName,
            onDismiss = { renamingRow = null },
            onConfirm = { name ->
                renaming.key?.let { viewModel.renameDevice(it, name) }
                renamingRow = null
            },
        )
    }
}

private fun devicesSubtitle(state: DevicesUiState): String? {
    if (!state.hasSnapshot) return null
    val date = formatSnapshotDate(state.lastRefreshMillis)
    val mode = if (state.isFromCache) "en cache" else "en direct"
    val count = state.devices.size
    return if (date != null) "$count appareils · $date · $mode" else "$count appareils · $mode"
}

/**
 * The search field, filters, sort menu and grouped device list.
 *
 * Public so instrumented tests can render it with a hand-built state.
 */
@Composable
fun DeviceList(
    state: DevicesUiState,
    onQueryChange: (String) -> Unit,
    onFilterChange: (DeviceBandFilter) -> Unit,
    onSortChange: (DeviceSort) -> Unit,
    onDeviceClick: (DeviceRow) -> Unit,
    onRenameClick: (DeviceRow) -> Unit,
    modifier: Modifier = Modifier,
    localNetworkPermissionState: LocalNetworkPermissionState? = null,
    onRequestLocalNetworkPermission: (() -> Unit)? = null,
    onOpenAppSettings: (() -> Unit)? = null,
    vpnPresent: Boolean = false,
) {
    val rows = state.filteredRows
    val groups = remember(rows) { groupRows(rows) }
    val nowMillis = System.currentTimeMillis()
    val hasActiveFilterOrQuery = state.query.isNotBlank() || state.filter != DeviceBandFilter.ALL

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = WifiDims.Space4),
    ) {
        if (state.hasStaleData) {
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
                                            .testTag("devices_permission_allow"),
                                    ) {
                                        Text("Autoriser l'accès")
                                    }
                                }
                                if (onOpenAppSettings != null) {
                                    TextButton(
                                        onClick = onOpenAppSettings,
                                        modifier = Modifier
                                            .heightIn(min = WifiDims.TouchMin)
                                            .testTag("devices_permission_settings"),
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
            Spacer(Modifier.height(WifiDims.Space2))
        }

        if (vpnPresent && state.errorMessage != null &&
            state.staleDataReason == StaleDataReason.SYNC_FAILED
        ) {
            VpnNoticeCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("devices_vpn_hint"),
            )
            Spacer(Modifier.height(WifiDims.Space2))
        }

        Column(modifier = Modifier.imePadding()) {
            val glass = WifiAdminGlass.colors
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                label = { Text("Rechercher un appareil") },
                placeholder = { Text("Nom, adresse IP ou MAC") },
                singleLine = true,
                shape = RoundedCornerShape(WifiDims.RadiusHero),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = glass.elevatedFill,
                    unfocusedContainerColor = glass.standardFill,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(
                        alpha = if (glass.isDark) 0.65f else 0.75f
                    ),
                ),
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (state.query.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier
                                .heightIn(min = WifiDims.TouchMin)
                                .testTag("devices_clear_search"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Effacer la recherche",
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("devices_search_field"),
            )

            Spacer(Modifier.height(WifiDims.Space2))

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = WifiDims.TouchMin),
                horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                contentPadding = PaddingValues(end = WifiDims.Space2),
            ) {
                items(
                    items = DeviceBandFilter.entries,
                    key = { it.name },
                ) { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(filter.label) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .heightIn(min = WifiDims.TouchMin)
                            .testTag("filter_${filter.name}"),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SortMenu(sort = state.sort, onSortChange = onSortChange)
            }
        }

        when {
            rows.isEmpty() -> {
                val reason = state.emptyReason
                EmptyState(
                    message = if (reason == null) {
                        "Aucun appareil."
                    } else {
                        deviceEmptyMessage(
                            reason = reason,
                            query = state.query.trim(),
                            bandLabel = state.filter.label,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    action = if (hasActiveFilterOrQuery) {
                        {
                            OutlinedButton(
                                onClick = {
                                    onQueryChange("")
                                    onFilterChange(DeviceBandFilter.ALL)
                                },
                                modifier = Modifier.heightIn(min = WifiDims.TouchMin),
                            ) {
                                Text("Réinitialiser les filtres")
                            }
                        }
                    } else {
                        null
                    },
                )
            }

            else -> {
                val animEnabled = rememberAnimationEnabled()
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        top = WifiDims.Space1,
                        bottom = WifiDims.FloatingNavBottomInset,
                    ),
                    verticalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                ) {
                    groups.forEach { (section, sectionRows) ->
                        item(key = "header-${section.name}", contentType = "header") {
                            SectionHeader(
                                title = section.title,
                                count = sectionRows.size,
                                modifier = Modifier.animateItem(
                                    fadeInSpec = if (animEnabled) tween(WifiMotion.DurationShort) else null,
                                    fadeOutSpec = if (animEnabled) tween(WifiMotion.DurationMicro) else null,
                                    placementSpec = if (animEnabled) tween(WifiMotion.DurationMedium) else null,
                                ),
                            )
                        }
                        items(
                            items = sectionRows,
                            key = { it.key ?: "pos:${it.device.ip}|${it.device.mac}" },
                            contentType = { "device" },
                        ) { row ->
                            DeviceCard(
                                row = row,
                                cached = state.isFromCache,
                                nowMillis = nowMillis,
                                onClick = { onDeviceClick(row) },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = if (animEnabled) tween(WifiMotion.DurationShort) else null,
                                    fadeOutSpec = if (animEnabled) tween(WifiMotion.DurationMicro) else null,
                                    placementSpec = if (animEnabled) tween(WifiMotion.DurationMedium) else null,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Sort menu with proper sort icon. */
@Composable
private fun SortMenu(
    sort: DeviceSort,
    onSortChange: (DeviceSort) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        TextButton(
            onClick = { expanded = true },
            modifier = Modifier
                .heightIn(min = WifiDims.TouchMin)
                .testTag("devices_sort_button"),
        ) {
            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(WifiDims.Space1))
            Text("Trier : ${sort.label}")
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.testTag("devices_sort_menu"),
        ) {
            DeviceSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        onSortChange(option)
                        expanded = false
                    },
                    leadingIcon = {
                        RadioButton(selected = option == sort, onClick = null)
                    },
                    modifier = Modifier.testTag("devices_sort_option_${option.name}"),
                )
            }
        }
    }
}

/** One device card in frosted glass. */
@Composable
private fun DeviceCard(
    row: DeviceRow,
    cached: Boolean,
    nowMillis: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val device = row.device
    val rssi = row.rssiDbm
    val showSignal = rssi != null && device.presence == DevicePresence.ACTIVE

    GlassSurface(
        tier = GlassTier.Standard,
        shape = RoundedCornerShape(WifiDims.RadiusCard),
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WifiDims.Space4, vertical = WifiDims.CardPaddingV),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DeviceIconBadge(
                icon = deviceCategoryIcon(
                    displayName = row.displayName,
                    originalName = row.originalName,
                    isCabled = device.presence == DevicePresence.CABLED,
                ),
                highlighted = device.presence == DevicePresence.ACTIVE || device.presence == DevicePresence.CABLED,
            )
            Spacer(Modifier.width(WifiDims.Space3))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .testTag("device_card_${row.key.orEmpty()}"),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = row.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (row.hasCustomName) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                row.originalName?.let { original ->
                    Text(
                        text = "Router : $original",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = buildString {
                        append(device.ip)
                        append(" · ")
                        append(device.bands.label())
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                if (device.presence != DevicePresence.ACTIVE &&
                    device.presence != DevicePresence.CABLED
                ) {
                    row.lastSeenMillis?.let { lastSeen ->
                        val relative = formatLastSeen(lastSeen, nowMillis)
                        Text(
                            text = if (relative != null) {
                                "$relative — ${formatSnapshotDate(lastSeen) ?: ""}"
                            } else {
                                "Dernière observation : ${formatSnapshotDate(lastSeen) ?: ""}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(Modifier.width(WifiDims.Space2))

            if (showSignal) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SignalBars(rssiDbm = rssi)
                    Text(
                        text = "$rssi dBm",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = signalQualityLabel(rssi),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(WifiDims.Space2))
            }

            PresenceBadge(presence = device.presence, cached = cached)
        }
    }
}

/** High-contrast presence pill badge (>= 4.5:1 on white text). */
@Composable
private fun PresenceBadge(
    presence: DevicePresence,
    cached: Boolean,
    modifier: Modifier = Modifier,
) {
    val text = if (cached) presence.cachedLabel() else presence.label()
    Surface(
        modifier = modifier
            .heightIn(min = WifiDims.BadgeMinH)
            .semantics {
                stateDescription = text
            },
        shape = RoundedCornerShape(50),
        color = if (cached) presence.cachedBadgeColor() else presence.badgeColor(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            modifier = Modifier.padding(
                horizontal = WifiDims.BadgePaddingH,
                vertical = WifiDims.BadgePaddingV,
            ),
        )
    }
}

/** Local rename dialog (router name stays untouched). */
@Composable
fun RenameDeviceDialog(
    initialName: String?,
    originalName: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var value by rememberSaveable(initialName) { mutableStateOf(initialName.orEmpty()) }

    val trimmed = value.trim()
    val canSave = trimmed.isNotEmpty() && trimmed != initialName?.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier.testTag("rename_dialog"),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Renommer l'appareil") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(WifiDims.Space3)) {
                if (originalName != null) {
                    Text(
                        text = "Le nom du routeur reste inchangé : « $originalName ».",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = { if (it.length <= MAX_ALIAS_LENGTH) value = it },
                    label = { Text("Nom personnalisé") },
                    placeholder = { Text("ex. Téléphone de Marie") },
                    singleLine = true,
                    shape = RoundedCornerShape(WifiDims.RadiusMd),
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Done,
                        autoCorrectEnabled = false,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (canSave) onConfirm(trimmed)
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_dialog_field"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(trimmed) },
                enabled = canSave,
                modifier = Modifier.testTag("rename_dialog_confirm"),
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("rename_dialog_dismiss"),
            ) {
                Text("Annuler")
            }
        },
    )
}

private const val MAX_ALIAS_LENGTH = 64

/** Device detail bottom sheet. */
@Composable
internal fun DeviceDetailSheet(
    row: DeviceRow,
    cached: Boolean,
    capturedAtMillis: Long?,
    onRename: () -> Unit,
    onRemoveName: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val device = row.device
    val glass = WifiAdminGlass.colors
    var detailsExpanded by rememberSaveable { mutableStateOf(true) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = WifiDims.Space5, end = WifiDims.Space5, bottom = WifiDims.Space6),
        verticalArrangement = Arrangement.spacedBy(WifiDims.Space3),
    ) {
        // 1. Clean identity header (icon + title + presence badge, router name only when aliased)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DeviceIconBadge(
                icon = deviceCategoryIcon(
                    displayName = row.displayName,
                    originalName = row.originalName,
                    isCabled = device.presence == DevicePresence.CABLED,
                ),
                highlighted = device.presence == DevicePresence.ACTIVE || device.presence == DevicePresence.CABLED,
            )
            Spacer(Modifier.width(WifiDims.Space3))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = row.displayName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("device_detail_name"),
                )
                if (row.hasCustomName && row.originalName != null) {
                    Text(
                        text = "Nom du routeur : ${row.originalName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("device_detail_original_name"),
                    )
                }
            }
            Spacer(Modifier.width(WifiDims.Space2))
            PresenceBadge(presence = device.presence, cached = cached)
        }

        // 2. Scannable key-metrics strip (IP, Band, Signal)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
        ) {
            DetailMetricTile(
                label = "Adresse IP",
                value = device.ip.ifBlank { "—" },
                modifier = Modifier.weight(1.25f),
            )
            DetailMetricTile(
                label = "Connexion",
                value = device.bands.label(),
                modifier = Modifier.weight(1f),
            )
            device.signal?.rssiDbm?.let { rssi ->
                DetailMetricTile(
                    label = "Signal",
                    value = "$rssi dBm",
                    modifier = Modifier.weight(1f),
                    trailing = { SignalBars(rssiDbm = rssi) },
                )
            }
        }

        // 3. Thumb-friendly action bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
        ) {
            FilledTonalButton(
                onClick = onRename,
                enabled = row.key != null,
                shape = RoundedCornerShape(WifiDims.RadiusMd),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = WifiDims.TouchMin)
                    .testTag("device_detail_rename_button"),
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(WifiDims.Space2))
                Text("Renommer")
            }
            if (row.hasCustomName && row.key != null) {
                OutlinedButton(
                    onClick = onRemoveName,
                    shape = RoundedCornerShape(WifiDims.RadiusMd),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = WifiDims.TouchMin)
                        .testTag("device_detail_remove_alias_button"),
                ) {
                    Text(
                        text = "Retirer le surnom",
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // 4. Unified Status & Activity card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(WifiDims.RadiusCard),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WifiDims.Space4, vertical = WifiDims.Space3),
                verticalArrangement = Arrangement.spacedBy(WifiDims.Space1),
            ) {
                Text(
                    text = "État et activité",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                DetailRow(
                    label = "État",
                    value = if (cached) device.presence.cachedLabel() else device.presence.label(),
                    modifier = Modifier.testTag("device_detail_state"),
                )
                HorizontalDivider(color = glass.divider)
                val lastSeen = row.lastSeenMillis
                DetailRow(
                    label = "Dernière observation",
                    value = if (lastSeen == null) {
                        NEVER_SEEN_MESSAGE
                    } else {
                        val date = formatSnapshotDate(lastSeen) ?: ""
                        val relative = formatLastSeen(lastSeen, System.currentTimeMillis())
                        if (relative != null) "$relative — $date" else date
                    },
                    modifier = Modifier.testTag("device_detail_last_seen"),
                )
                if (cached) {
                    Text(
                        text = formatSnapshotDate(capturedAtMillis)?.let { date ->
                            "Données en cache du $date."
                        } ?: "Données en cache.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 5. Collapsible Technical Details card (no redundant IP/Band/Signal duplication)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(WifiDims.RadiusCard),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = WifiDims.Space4, vertical = WifiDims.Space2),
            ) {
                val fadeMs = rememberFadeMillis(WifiMotion.DurationShort)
                val chevronRotation by animateFloatAsState(
                    targetValue = if (detailsExpanded) 180f else 0f,
                    animationSpec = tween(fadeMs, easing = WifiMotion.StandardEasing),
                    label = "DetailsChevronRotation",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Détails techniques",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() },
                    )
                    TextButton(
                        onClick = { detailsExpanded = !detailsExpanded },
                        modifier = Modifier.heightIn(min = WifiDims.TouchMin),
                    ) {
                        Text(if (detailsExpanded) "Réduire" else "Voir tout")
                        Spacer(Modifier.width(WifiDims.Space1))
                        Icon(
                            imageVector = Icons.Default.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier
                                .size(18.dp)
                                .rotate(chevronRotation),
                        )
                    }
                }

                AnimatedVisibility(
                    visible = detailsExpanded,
                    enter = fadeIn(tween(fadeMs, easing = WifiMotion.DecelerateEasing)) +
                        expandVertically(tween(fadeMs, easing = WifiMotion.DecelerateEasing)),
                    exit = fadeOut(tween(fadeMs, easing = WifiMotion.ExitEasing)) +
                        shrinkVertically(tween(fadeMs, easing = WifiMotion.ExitEasing)),
                ) {
                    Column(modifier = Modifier.padding(bottom = WifiDims.Space2)) {
                        DetailRow(label = "Adresse MAC", value = device.mac)
                        HorizontalDivider(color = glass.divider)
                        DetailRow(label = "Adresse IP", value = device.ip.ifBlank { "—" })
                        HorizontalDivider(color = glass.divider)
                        DetailRow(label = "Bandes", value = device.bands.label())

                        device.ipv6?.takeIf { it.isNotBlank() }?.let {
                            HorizontalDivider(color = glass.divider)
                            DetailRow(label = "IPv6", value = it)
                        }

                        device.signal?.ssid?.takeIf { it.isNotBlank() }?.let {
                            HorizontalDivider(color = glass.divider)
                            DetailRow(label = "Réseau", value = it)
                        }

                        device.signal?.rssiDbm?.let {
                            HorizontalDivider(color = glass.divider)
                            DetailRow(label = "Qualité signal", value = signalQualityLabel(it))
                        }

                        device.signal?.txRateMbps?.takeIf { it.isNotBlank() }?.let {
                            HorizontalDivider(color = glass.divider)
                            DetailRow(label = "Débit envoi", value = "$it Mbit/s")
                        }

                        device.signal?.rxRateMbps?.takeIf { it.isNotBlank() }?.let {
                            HorizontalDivider(color = glass.divider)
                            DetailRow(label = "Débit réception", value = "$it Mbit/s")
                        }

                        device.interfaceName.takeIf { it.isNotBlank() }?.let {
                            HorizontalDivider(color = glass.divider)
                            DetailRow(label = "Interface", value = it)
                        }

                        device.leaseExpiry?.takeIf { it.isNotBlank() }?.let {
                            HorizontalDivider(color = glass.divider)
                            DetailRow(label = "Bail DHCP", value = it)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(WifiDims.RadiusMd),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WifiDims.Space3, vertical = WifiDims.Space2),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(WifiDims.Space1),
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                trailing?.invoke()
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Previews — fictional data, clearly labelled as demonstration.
// ---------------------------------------------------------------------------

private val sampleDevices = listOf(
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
)

@Preview(showBackground = true, name = "Liste — clair")
@Composable
private fun DeviceListPreview() {
    WifiAdminTheme(darkTheme = false, dynamicColor = false) {
        GlassBackdrop {
            DeviceList(
                state = DevicesUiState(
                    isLoading = false,
                    devices = sampleDevices,
                    query = "",
                    filter = DeviceBandFilter.ALL,
                    sort = DeviceSort.NAME,
                    lastRefreshMillis = null,
                    errorMessage = null,
                ),
                onQueryChange = {},
                onFilterChange = {},
                onSortChange = {},
                onDeviceClick = {},
                onRenameClick = {},
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Preview(showBackground = true, name = "Liste — sombre")
@Composable
private fun DeviceListDarkPreview() {
    WifiAdminTheme(darkTheme = true, dynamicColor = false) {
        GlassBackdrop {
            DeviceList(
                state = DevicesUiState(
                    isLoading = false,
                    devices = sampleDevices,
                    query = "",
                    filter = DeviceBandFilter.ALL,
                    sort = DeviceSort.SIGNAL,
                    lastRefreshMillis = null,
                    errorMessage = null,
                ),
                onQueryChange = {},
                onFilterChange = {},
                onSortChange = {},
                onDeviceClick = {},
                onRenameClick = {},
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
