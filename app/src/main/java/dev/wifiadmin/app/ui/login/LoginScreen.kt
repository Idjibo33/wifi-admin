package dev.wifiadmin.app.ui.login

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.wifiadmin.app.data.LocalNetworkPermissionState
import dev.wifiadmin.app.data.LocalNetworkPermissionStatus
import dev.wifiadmin.app.data.VPN_MAY_AFFECT_MESSAGE
import dev.wifiadmin.app.ui.components.EXPIRY_MESSAGE
import dev.wifiadmin.app.ui.components.GlassBackdrop
import dev.wifiadmin.app.ui.components.GlassSurface
import dev.wifiadmin.app.ui.components.GlassTier
import dev.wifiadmin.app.ui.components.LOCAL_NETWORK_PERMISSION_MESSAGE
import dev.wifiadmin.app.ui.components.rememberFadeMillis
import dev.wifiadmin.app.ui.theme.WifiAdminGlass
import dev.wifiadmin.app.ui.theme.WifiAdminTheme
import dev.wifiadmin.app.ui.theme.WifiDims
import dev.wifiadmin.app.ui.theme.WifiMotion

/**
 * The connection screen.
 *
 * The password is held in a local Compose state and is neither part of the
 * ViewModel's state nor persisted anywhere.
 */
@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    onConnected: () -> Unit,
    modifier: Modifier = Modifier,
    localNetworkPermissionState: LocalNetworkPermissionState? = null,
    onRequestLocalNetworkPermission: (() -> Unit)? = null,
    onOpenAppSettings: (() -> Unit)? = null,
    isVpnPresent: () -> Boolean = { false },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()

    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    val canSubmit = !state.isConnecting &&
        state.host.isNotBlank() &&
        state.username.isNotBlank() &&
        password.isNotEmpty()

    LaunchedEffect(localNetworkPermissionState?.status) {
        if (localNetworkPermissionState?.status == LocalNetworkPermissionStatus.Granted) {
            viewModel.clearLocalNetworkPermissionDenied()
        }
    }

    if (result == LoginResult.Success) {
        LaunchedEffect(Unit) {
            password = ""
            onConnected()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = WifiDims.Space6, vertical = WifiDims.Space6),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(WifiDims.Space4),
        ) {
            // Brand emblem
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(WifiDims.Space2),
            ) {
                GlassSurface(
                    tier = GlassTier.Tinted,
                    shape = CircleShape,
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = null,
                            modifier = Modifier.size(34.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                Text(
                    text = "WiFi Admin",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Administration locale de votre routeur",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            // Frosted glass credential panel
            GlassSurface(
                tier = GlassTier.Elevated,
                shape = RoundedCornerShape(WifiDims.RadiusHero),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(WifiDims.Space5),
                    verticalArrangement = Arrangement.spacedBy(WifiDims.Space4),
                ) {
                    DetectedRouterRow(
                        host = state.host,
                        wasDetected = state.hostWasDetected,
                    )

                    val glass = WifiAdminGlass.colors
                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = glass.elevatedFill,
                        unfocusedContainerColor = glass.standardFill,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(
                            alpha = if (glass.isDark) 0.65f else 0.75f
                        ),
                    )

                    OutlinedTextField(
                        value = state.username,
                        onValueChange = viewModel::onUsernameChanged,
                        label = { Text("Nom d'utilisateur") },
                        singleLine = true,
                        enabled = !state.isConnecting,
                        shape = RoundedCornerShape(WifiDims.RadiusMd),
                        colors = fieldColors,
                        leadingIcon = {
                            Icon(Icons.Default.Person, contentDescription = null)
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = WifiDims.FieldMin)
                            .testTag("login_username_field"),
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Mot de passe") },
                        singleLine = true,
                        enabled = !state.isConnecting,
                        shape = RoundedCornerShape(WifiDims.RadiusMd),
                        colors = fieldColors,
                        leadingIcon = {
                            Icon(Icons.Default.Lock, contentDescription = null)
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { passwordVisible = !passwordVisible },
                                modifier = Modifier.heightIn(min = WifiDims.TouchMin),
                            ) {
                                Icon(
                                    imageVector = if (passwordVisible) {
                                        Icons.Default.VisibilityOff
                                    } else {
                                        Icons.Default.Visibility
                                    },
                                    contentDescription = if (passwordVisible) {
                                        "Masquer le mot de passe"
                                    } else {
                                        "Afficher le mot de passe"
                                    },
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (canSubmit) {
                                    viewModel.connect(state.host, state.username, password)
                                }
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = WifiDims.FieldMin)
                            .testTag("login_password_field"),
                    )

                    val btnFadeMs = rememberFadeMillis(WifiMotion.DurationShort)
                    Button(
                        onClick = { viewModel.connect(state.host, state.username, password) },
                        enabled = canSubmit,
                        shape = RoundedCornerShape(WifiDims.RadiusMd),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = WifiDims.FieldMin)
                            .testTag("login_connect_button"),
                    ) {
                        AnimatedContent(
                            targetState = state.isConnecting,
                            transitionSpec = {
                                fadeIn(tween(btnFadeMs, easing = WifiMotion.DecelerateEasing)) togetherWith
                                    fadeOut(tween(btnFadeMs, easing = WifiMotion.ExitEasing))
                            },
                            label = "LoginButtonContent",
                        ) { connecting ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (connecting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(Modifier.width(WifiDims.Space2))
                                    Text("Connexion…")
                                } else {
                                    Text("Se connecter")
                                }
                            }
                        }
                    }
                }
            }

            LoginResultMessage(
                result = result,
                localNetworkPermissionState = localNetworkPermissionState,
                onRequestLocalNetworkPermission = onRequestLocalNetworkPermission,
                onOpenAppSettings = onOpenAppSettings,
            )

            // Bandeau permission avant toute erreur (cas initial Required).
            val bannerFadeMs = rememberFadeMillis(WifiMotion.DurationShort)
            AnimatedVisibility(
                visible = localNetworkPermissionState?.blocksLocalNetwork == true &&
                    result == LoginResult.None,
                enter = fadeIn(tween(bannerFadeMs, easing = WifiMotion.DecelerateEasing)) +
                    expandVertically(tween(bannerFadeMs, easing = WifiMotion.DecelerateEasing)),
                exit = fadeOut(tween(bannerFadeMs, easing = WifiMotion.ExitEasing)) +
                    shrinkVertically(tween(bannerFadeMs, easing = WifiMotion.ExitEasing)),
            ) {
                localNetworkPermissionState?.let { permState ->
                    PermissionBanner(
                        state = permState,
                        onRequestLocalNetworkPermission = onRequestLocalNetworkPermission,
                        onOpenAppSettings = onOpenAppSettings,
                    )
                }
            }

            // Indication prudente VPN : uniquement quand un échec timeout ou
            // routeur inaccessible coexiste avec un VPN présent.
            AnimatedVisibility(
                visible = shouldShowLoginVpnHint(result, isVpnPresent()),
                enter = fadeIn(tween(bannerFadeMs, easing = WifiMotion.DecelerateEasing)) +
                    expandVertically(tween(bannerFadeMs, easing = WifiMotion.DecelerateEasing)),
                exit = fadeOut(tween(bannerFadeMs, easing = WifiMotion.ExitEasing)) +
                    shrinkVertically(tween(bannerFadeMs, easing = WifiMotion.ExitEasing)),
            ) {
                GlassSurface(
                    tier = GlassTier.Warning,
                    shape = RoundedCornerShape(WifiDims.RadiusCard),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_vpn_hint"),
                ) {
                    Column(
                        modifier = Modifier.padding(WifiDims.Space4),
                        verticalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                    ) {
                        Text(
                            text = "VPN actif",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = VPN_MAY_AFFECT_MESSAGE,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                            modifier = Modifier.padding(top = WifiDims.Space1),
                        ) {
                            Button(
                                onClick = {
                                    viewModel.connect(state.host, state.username, password)
                                },
                                enabled = canSubmit,
                                modifier = Modifier
                                    .heightIn(min = WifiDims.TouchMin)
                                    .testTag("login_vpn_retry_button"),
                            ) {
                                Text("Réessayer")
                            }
                        }
                    }
                }
            }

            Text(
                text = "Connexion locale uniquement. Le mot de passe n'est pas conservé.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("login_local_only_notice"),
            )
        }
    }
}

/**
 * Décide si l'indication VPN doit être affichée sur l'écran de connexion.
 */
fun shouldShowLoginVpnHint(result: LoginResult, vpnPresent: Boolean): Boolean =
    vpnPresent && (result == LoginResult.Timeout || result == LoginResult.NetworkError)

@Composable
private fun DetectedRouterRow(host: String, wasDetected: Boolean) {
    val glass = WifiAdminGlass.colors
    GlassSurface(
        tier = if (wasDetected) GlassTier.Tinted else GlassTier.Standard,
        shape = RoundedCornerShape(WifiDims.RadiusMd),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = WifiDims.Space4, vertical = WifiDims.Space3),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(WifiDims.Space3),
        ) {
            Icon(
                imageVector = if (wasDetected) {
                    Icons.Default.CheckCircle
                } else {
                    Icons.Default.Router
                },
                contentDescription = null,
                modifier = Modifier.size(WifiDims.IconBanner),
                tint = if (wasDetected) glass.signalGood else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (wasDetected) "Routeur détecté" else "Routeur non détecté",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (wasDetected) {
                        host
                    } else {
                        "$host (adresse par défaut) — vérifiez le Wi-Fi"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LoginResultMessage(
    result: LoginResult,
    localNetworkPermissionState: LocalNetworkPermissionState? = null,
    onRequestLocalNetworkPermission: (() -> Unit)? = null,
    onOpenAppSettings: (() -> Unit)? = null,
) {
    val fadeMs = rememberFadeMillis(WifiMotion.DurationShort)
    AnimatedVisibility(
        visible = result != LoginResult.None && result != LoginResult.Success,
        enter = fadeIn(tween(fadeMs, easing = WifiMotion.DecelerateEasing)) +
            expandVertically(tween(fadeMs, easing = WifiMotion.DecelerateEasing)),
        exit = fadeOut(tween(fadeMs, easing = WifiMotion.ExitEasing)) +
            shrinkVertically(tween(fadeMs, easing = WifiMotion.ExitEasing)),
    ) {
        when (result) {
            LoginResult.None -> Unit
            LoginResult.Success -> Unit
            LoginResult.InvalidCredentials -> MessageCard(
                text = "Identifiants refusés par le routeur.",
                isError = true,
            )
            LoginResult.NetworkError -> MessageCard(
                text = "Le routeur est injoignable. Vérifiez que le téléphone est " +
                    "connecté au Wi-Fi du routeur, puis réessayez.",
                isError = true,
            )
            LoginResult.Timeout -> MessageCard(
                text = "Le routeur n'a pas répondu à temps. Vérifiez le Wi-Fi, " +
                    "puis réessayez.",
                isError = true,
            )
            LoginResult.SessionExpired -> MessageCard(
                text = EXPIRY_MESSAGE,
                isError = false,
            )
            LoginResult.UnexpectedResponse -> MessageCard(
                text = "Le routeur a répondu de façon inattendue.",
                isError = true,
            )
            LoginResult.LocalNetworkPermissionDenied -> MessageCard(
                text = LOCAL_NETWORK_PERMISSION_MESSAGE,
                isError = true,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                    modifier = Modifier.padding(top = WifiDims.Space2),
                ) {
                    if (localNetworkPermissionState?.canAskAgain == true &&
                        onRequestLocalNetworkPermission != null
                    ) {
                        Button(
                            onClick = onRequestLocalNetworkPermission,
                            modifier = Modifier
                                .heightIn(min = WifiDims.TouchMin)
                                .testTag("login_permission_allow_button"),
                        ) {
                            Text("Autoriser l'accès")
                        }
                    }
                    if (onOpenAppSettings != null) {
                        TextButton(
                            onClick = onOpenAppSettings,
                            modifier = Modifier
                                .heightIn(min = WifiDims.TouchMin)
                                .testTag("login_permission_settings_button"),
                        ) {
                            Text("Ouvrir les paramètres")
                        }
                    }
                }
            }
            is LoginResult.Cooldown -> MessageCard(
                text = result.retryAfterSeconds?.let { seconds ->
                    "Trop de tentatives. Le routeur refuse les connexions " +
                        "pendant encore $seconds secondes."
                } ?: "Le routeur n'a pas ouvert de session. Patientez quelques " +
                    "minutes avant de réessayer.",
                isError = true,
            )
        }
    }
}

@Composable
private fun MessageCard(
    text: String,
    isError: Boolean,
    actions: @Composable (() -> Unit)? = null,
) {
    GlassSurface(
        tier = if (isError) GlassTier.Error else GlassTier.Warning,
        shape = RoundedCornerShape(WifiDims.RadiusCard),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Assertive },
    ) {
        Column(modifier = Modifier.padding(WifiDims.Space4)) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (actions != null) {
                actions()
            }
        }
    }
}

@Composable
private fun PermissionBanner(
    state: LocalNetworkPermissionState,
    onRequestLocalNetworkPermission: (() -> Unit)?,
    onOpenAppSettings: (() -> Unit)?,
) {
    GlassSurface(
        tier = GlassTier.Warning,
        shape = RoundedCornerShape(WifiDims.RadiusCard),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(modifier = Modifier.padding(WifiDims.Space4)) {
            Text(
                text = LOCAL_NETWORK_PERMISSION_MESSAGE,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(WifiDims.Space2),
                modifier = Modifier.padding(top = WifiDims.Space2),
            ) {
                if (state.canAskAgain && onRequestLocalNetworkPermission != null) {
                    Button(
                        onClick = onRequestLocalNetworkPermission,
                        modifier = Modifier
                            .heightIn(min = WifiDims.TouchMin)
                            .testTag("login_permission_banner_allow"),
                    ) {
                        Text("Autoriser l'accès")
                    }
                }
                if (onOpenAppSettings != null) {
                    TextButton(
                        onClick = onOpenAppSettings,
                        modifier = Modifier
                            .heightIn(min = WifiDims.TouchMin)
                            .testTag("login_permission_banner_settings"),
                    ) {
                        Text("Ouvrir les paramètres")
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "Connexion — clair")
@Composable
private fun LoginPreview() {
    WifiAdminTheme(darkTheme = false, dynamicColor = false) {
        GlassBackdrop {
            Box(Modifier.padding(WifiDims.Space4)) {
                DetectedRouterRow(host = "192.168.1.1", wasDetected = true)
            }
        }
    }
}

@Preview(showBackground = true, name = "Connexion — sombre")
@Composable
private fun LoginDarkPreview() {
    WifiAdminTheme(darkTheme = true, dynamicColor = false) {
        GlassBackdrop {
            Box(Modifier.padding(WifiDims.Space4)) {
                DetectedRouterRow(host = "192.168.1.1", wasDetected = false)
            }
        }
    }
}
