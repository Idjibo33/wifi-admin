package dev.wifiadmin.app.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.wifiadmin.app.data.ThemeMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.wifiadmin.app.ui.components.AppTopBar
import dev.wifiadmin.app.ui.components.DetailRow
import dev.wifiadmin.app.ui.components.GlassBackdrop
import dev.wifiadmin.app.ui.components.GlassSurface
import dev.wifiadmin.app.ui.components.GlassTier
import dev.wifiadmin.app.ui.components.rememberFadeMillis
import dev.wifiadmin.app.ui.components.rememberLocalPhoneName
import dev.wifiadmin.app.ui.theme.WifiAdminGlass
import dev.wifiadmin.app.ui.theme.WifiAdminTheme
import dev.wifiadmin.app.ui.theme.WifiDims
import dev.wifiadmin.app.ui.theme.WifiMotion

/**
 * The settings screen.
 *
 * Only the administrator name is persisted. The password is never stored and
 * the router address is resolved from the current Wi-Fi gateway.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    appVersionName: String,
    routerDisplayName: String,
    onDisconnected: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmDisconnect by rememberSaveable { mutableStateOf(false) }
    val glass = WifiAdminGlass.colors
    val phoneName = rememberLocalPhoneName()

    val canSave = !state.isSaving && state.username.isNotBlank()
    val topBarInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 72.dp
    val topBarHaze = androidx.compose.runtime.remember { HazeState() }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(topBarHaze)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = WifiDims.Space4,
                    top = topBarInset,
                    end = WifiDims.Space4,
                    bottom = WifiDims.FloatingNavBottomInset,
                ),
            verticalArrangement = Arrangement.spacedBy(WifiDims.Space4),
        ) {
            SettingsSection(title = "Apparence") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    ThemeMode.entries.forEachIndexed { index, mode ->
                        val icon = when (mode) {
                            ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                            ThemeMode.LIGHT -> Icons.Default.LightMode
                            ThemeMode.DARK -> Icons.Default.DarkMode
                        }
                        SegmentedButton(
                            selected = state.themeMode == mode,
                            onClick = { viewModel.onThemeModeChanged(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = ThemeMode.entries.size,
                            ),
                            icon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            modifier = Modifier
                                .heightIn(min = WifiDims.TouchMin)
                                .testTag("settings_theme_${mode.name}"),
                        ) {
                            Text(
                                text = mode.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            SettingsSection(title = "Compte administrateur") {
                OutlinedTextField(
                    value = state.username,
                    onValueChange = viewModel::onUsernameChanged,
                    label = { Text("Nom d'utilisateur") },
                    singleLine = true,
                    shape = RoundedCornerShape(WifiDims.RadiusMd),
                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (canSave) viewModel.save()
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = WifiDims.FieldMin),
                )
                OutlinedButton(
                    onClick = viewModel::save,
                    enabled = canSave,
                    shape = RoundedCornerShape(WifiDims.RadiusMd),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = WifiDims.TouchMin)
                        .testTag("settings_save_button"),
                ) {
                    Text("Enregistrer")
                }
                val savedFadeMs = rememberFadeMillis(WifiMotion.DurationShort)
                AnimatedVisibility(
                    visible = state.savedConfirmation,
                    enter = fadeIn(tween(savedFadeMs, easing = WifiMotion.DecelerateEasing)) +
                        expandVertically(tween(savedFadeMs, easing = WifiMotion.DecelerateEasing)),
                    exit = fadeOut(tween(savedFadeMs, easing = WifiMotion.ExitEasing)) +
                        shrinkVertically(tween(savedFadeMs, easing = WifiMotion.ExitEasing)),
                ) {
                    Text(
                        text = "Paramètres enregistrés.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }

            SettingsSection(title = "Session") {
                Text(
                    text = "Se déconnecter fermera la session sur ce téléphone et effacera les données consultées de la mémoire locale.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { confirmDisconnect = true },
                    shape = RoundedCornerShape(WifiDims.RadiusMd),
                    border = BorderStroke(WifiDims.BorderHairline, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = WifiDims.TouchMin)
                        .testTag("settings_disconnect_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.width(WifiDims.Space2))
                    Text("Se déconnecter")
                }
            }

            SettingsSection(title = "Informations techniques") {
                DetailRow("Cet appareil", phoneName)
                HorizontalDivider(color = glass.divider)
                DetailRow("Type de routeur", routerDisplayName)
                HorizontalDivider(color = glass.divider)
                DetailRow("Version de l'application", appVersionName)
                HorizontalDivider(color = glass.divider)
                DetailRow("Mode d'accès", "Local uniquement (contrôles encadrés)")
            }
        }

        AppTopBar(
            title = "Réglages",
            subtitle = null,
            isRefreshing = false,
            isLoadingWithData = false,
            onRefresh = null,
            hazeState = topBarHaze,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Se déconnecter ?") },
            text = {
                Text(
                    "La session sera fermée et les données affichées seront effacées de la mémoire. " +
                        "Vous devrez vous reconnecter pour consulter la liste des appareils."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDisconnect = false
                        viewModel.disconnect(onDisconnected)
                    },
                    modifier = Modifier.testTag("settings_disconnect_confirm"),
                ) {
                    Text("Se déconnecter", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDisconnect = false }) { Text("Annuler") }
            },
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(WifiDims.Space2)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() },
        )
        GlassSurface(
            tier = GlassTier.Standard,
            shape = RoundedCornerShape(WifiDims.RadiusCard),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(WifiDims.Space4),
                verticalArrangement = Arrangement.spacedBy(WifiDims.Space3),
                content = { content() },
            )
        }
    }
}

@Preview(showBackground = true, name = "Réglages — clair")
@Composable
private fun SettingsSectionPreview() {
    WifiAdminTheme(darkTheme = false, dynamicColor = false) {
        GlassBackdrop {
            Column(Modifier.padding(WifiDims.Space4)) {
                SettingsSection(title = "Compte administrateur") {
                    Text("Aperçu — données de démonstration")
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Réglages — sombre")
@Composable
private fun SettingsDarkPreview() {
    WifiAdminTheme(darkTheme = true, dynamicColor = false) {
        GlassBackdrop {
            Column(Modifier.padding(WifiDims.Space4)) {
                SettingsSection(title = "Compte administrateur") {
                    Text("Aperçu — données de démonstration")
                }
            }
        }
    }
}
