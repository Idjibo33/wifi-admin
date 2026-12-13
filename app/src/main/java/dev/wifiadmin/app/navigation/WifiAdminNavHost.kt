package dev.wifiadmin.app.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.wifiadmin.app.AppContainer
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.wifiadmin.app.ui.components.GlassBackdrop
import dev.wifiadmin.app.ui.components.LocalHazeState
import dev.wifiadmin.app.ui.components.GlassFloatingNavBar
import dev.wifiadmin.app.ui.components.GlassNavigationRail
import dev.wifiadmin.app.ui.components.NavDestination
import dev.wifiadmin.app.ui.components.rememberFadeMillis
import dev.wifiadmin.app.ui.theme.WifiMotion
import dev.wifiadmin.app.ui.admin.RouterAdminScreen
import dev.wifiadmin.app.ui.admin.RouterAdminViewModel
import dev.wifiadmin.app.ui.dashboard.DashboardScreen
import dev.wifiadmin.app.ui.dashboard.DashboardViewModel
import dev.wifiadmin.app.ui.devices.DevicesScreen
import dev.wifiadmin.app.ui.devices.DevicesViewModel
import dev.wifiadmin.app.ui.diagnostics.NetworkDiagnosticsScreen
import dev.wifiadmin.app.ui.diagnostics.NetworkDiagnosticsViewModel
import dev.wifiadmin.app.ui.login.LoginScreen
import dev.wifiadmin.app.ui.login.LoginViewModel
import dev.wifiadmin.app.ui.settings.SettingsScreen
import dev.wifiadmin.app.ui.settings.SettingsViewModel

/** The screens of the application. */
sealed class Route(val path: String) {
    data object Login : Route("login")
    data object Dashboard : Route("dashboard")
    data object Devices : Route("devices")
    data object Settings : Route("settings")
    data object Diagnostics : Route("diagnostics")
    data object RouterAdmin : Route("router_admin")
}

private val MainDestinations = listOf(
    NavDestination(
        route = Route.Dashboard.path,
        label = "Accueil",
        icon = Icons.Outlined.Dashboard,
        selectedIcon = Icons.Filled.Dashboard,
    ),
    NavDestination(
        route = Route.Devices.path,
        label = "Appareils",
        icon = Icons.Outlined.Devices,
        selectedIcon = Icons.Filled.Devices,
    ),
    NavDestination(
        route = Route.RouterAdmin.path,
        label = "Routeur",
        icon = Icons.Outlined.Router,
        selectedIcon = Icons.Filled.Router,
    ),
    NavDestination(
        route = Route.Settings.path,
        label = "Réglages",
        icon = Icons.Outlined.Settings,
        selectedIcon = Icons.Filled.Settings,
    ),
)

/**
 * The root navigation graph wrapped in a single [GlassBackdrop] shell.
 *
 * Uses an adaptive frosted-glass floating pill bar on compact screens
 * (< 600 dp) and a glass navigation rail on expanded screens (>= 600 dp),
 * eliminating nested Scaffolds and duplicate window insets.
 */
@Composable
fun WifiAdminNavHost(
    container: AppContainer,
    appVersionName: String,
    modifier: Modifier = Modifier,
    localNetworkPermissionState: dev.wifiadmin.app.data.LocalNetworkPermissionState? = null,
    onRequestLocalNetworkPermission: (() -> Unit)? = null,
    onOpenAppSettings: (() -> Unit)? = null,
) {
    val navController = rememberNavController()
    val viewModelFactory = remember(container) { WifiAdminViewModelFactory(container) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val routerState by container.routerRepository.state.collectAsStateWithLifecycle()
    val currentRoute = currentDestination?.route
    val isExpandedWidth = LocalConfiguration.current.screenWidthDp >= 600

    // A confirmed expiry is the only event that sends the user back to the
    // login screen. The whole back stack is cleared so Back cannot reopen a
    // protected screen.
    LaunchedEffect(routerState.connection, currentRoute) {
        val onLogin = currentRoute == Route.Login.path
        val mustGoBack = shouldReturnToLogin(
            connection = routerState.connection,
            currentRoute = currentRoute,
        )
        val onProtectedWithoutSession = shouldLeaveProtectedScreen(
            connection = routerState.connection,
            currentRoute = currentRoute,
        )

        if (!onLogin && (mustGoBack || onProtectedWithoutSession)) {
            navController.navigate(Route.Login.path) {
                popUpTo(navController.graph.id) { inclusive = true }
                launchSingleTop = true
                restoreState = false
            }
        }
    }

    val showMainNav = MainDestinations.any { dest ->
        currentDestination?.hierarchy?.any { it.route == dest.route } == true
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(Route.Dashboard.path) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Re-evaluated whenever the router state or current route changes.
    val vpnPresent = remember(routerState, currentRoute) {
        container.networkMonitor.isVpnPresent()
    }

    val hazeState = remember { HazeState() }

    CompositionLocalProvider(LocalHazeState provides hazeState) {
    GlassBackdrop(modifier = modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (showMainNav && isExpandedWidth) {
                GlassNavigationRail(
                    destinations = MainDestinations,
                    currentRoute = currentDestination?.hierarchy?.firstOrNull()?.route,
                    onSelect = { dest -> navigateToTab(dest.route) },
                )
            }

            val navEnterMs = rememberFadeMillis(WifiMotion.DurationShort)
            val navExitMs = rememberFadeMillis(WifiMotion.DurationMicro)

            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = Route.Login.path,
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState),
                    enterTransition = { fadeIn(tween(navEnterMs, easing = WifiMotion.DecelerateEasing)) },
                    exitTransition = { fadeOut(tween(navExitMs, easing = WifiMotion.ExitEasing)) },
                    popEnterTransition = { fadeIn(tween(navEnterMs, easing = WifiMotion.DecelerateEasing)) },
                    popExitTransition = { fadeOut(tween(navExitMs, easing = WifiMotion.ExitEasing)) },
                ) {
                    composable(Route.Login.path) {
                        val viewModel: LoginViewModel = viewModel(factory = viewModelFactory)
                        LoginScreen(
                            viewModel = viewModel,
                            onConnected = {
                                navController.navigate(Route.Dashboard.path) {
                                    popUpTo(Route.Login.path) { inclusive = true }
                                }
                            },
                            localNetworkPermissionState = localNetworkPermissionState,
                            onRequestLocalNetworkPermission = onRequestLocalNetworkPermission,
                            onOpenAppSettings = onOpenAppSettings,
                            isVpnPresent = { container.networkMonitor.isVpnPresent() },
                        )
                    }
                    composable(Route.Dashboard.path) {
                        val viewModel: DashboardViewModel = viewModel(factory = viewModelFactory)
                        DashboardScreen(
                            viewModel = viewModel,
                            onSeeActives = { navigateToTab(Route.Devices.path) },
                            localNetworkPermissionState = localNetworkPermissionState,
                            onRequestLocalNetworkPermission = onRequestLocalNetworkPermission,
                            onOpenAppSettings = onOpenAppSettings,
                            vpnPresent = vpnPresent,
                        )
                    }
                    composable(Route.Diagnostics.path) {
                        val viewModel: NetworkDiagnosticsViewModel = viewModel(factory = viewModelFactory)
                        NetworkDiagnosticsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            localNetworkPermissionState = localNetworkPermissionState,
                            onRequestLocalNetworkPermission = onRequestLocalNetworkPermission,
                            onOpenAppSettings = onOpenAppSettings,
                        )
                    }
                    composable(Route.Devices.path) {
                        val viewModel: DevicesViewModel = viewModel(factory = viewModelFactory)
                        DevicesScreen(
                            viewModel = viewModel,
                            localNetworkPermissionState = localNetworkPermissionState,
                            onRequestLocalNetworkPermission = onRequestLocalNetworkPermission,
                            onOpenAppSettings = onOpenAppSettings,
                            vpnPresent = vpnPresent,
                        )
                    }
                    composable(Route.RouterAdmin.path) {
                        val viewModel: RouterAdminViewModel = viewModel(factory = viewModelFactory)
                        RouterAdminScreen(
                            viewModel = viewModel,
                            onOpenDiagnostics = { navController.navigate(Route.Diagnostics.path) },
                        )
                    }
                    composable(Route.Settings.path) {
                        val viewModel: SettingsViewModel = viewModel(factory = viewModelFactory)
                        SettingsScreen(
                            viewModel = viewModel,
                            appVersionName = appVersionName,
                            routerDisplayName = container.routerRepository.routerDisplayName,
                            onDisconnected = {
                                navController.navigate(Route.Login.path) {
                                    popUpTo(0) { inclusive = true }
                                }
                            },
                        )
                    }
                }

                if (showMainNav && !isExpandedWidth) {
                    GlassFloatingNavBar(
                        destinations = MainDestinations,
                        currentRoute = currentDestination?.hierarchy?.firstOrNull()?.route,
                        onSelect = { dest -> navigateToTab(dest.route) },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }
    }
}
