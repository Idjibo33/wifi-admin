package dev.wifiadmin.app.ui.diagnostics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.wifiadmin.app.data.ConnectionState
import dev.wifiadmin.app.data.DeviceMetadata
import dev.wifiadmin.app.data.LocalNetworkStatus
import dev.wifiadmin.app.data.NetworkMonitor
import dev.wifiadmin.app.data.RouterRepository
import dev.wifiadmin.app.data.diagnostics.NetworkHealthAnalyzer
import dev.wifiadmin.app.data.diagnostics.NetworkHealthSummary
import dev.wifiadmin.app.data.diagnostics.RouterLatencyOutcome
import dev.wifiadmin.app.data.diagnostics.RouterLatencyProbeResult
import dev.wifiadmin.app.data.diagnostics.RouterLatencyProber
import dev.wifiadmin.app.data.diagnostics.WifiLinkInfo
import dev.wifiadmin.app.data.diagnostics.WifiLinkInfoProvider
import dev.wifiadmin.router.DeviceSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Reason why a local router latency probe did not produce a measurement. */
enum class RouterLatencyError {
    NO_WIFI,
    PERMISSION_REQUIRED,
    NO_ROUTER_HOST,
    UNREACHABLE,
    TIMEOUT,
}

/** UI state of the Wi-Fi Diagnostics & Local Network Health screen. */
data class NetworkDiagnosticsUiState(
    val wifiLink: WifiLinkInfo? = null,
    val routerHost: String? = null,
    val isNetworkOk: Boolean = true,
    val vpnPresent: Boolean = false,
    val isProbingLatency: Boolean = false,
    val latencyResult: RouterLatencyProbeResult? = null,
    val latencyError: RouterLatencyError? = null,
    val latencyCancelled: Boolean = false,
    val healthSummary: NetworkHealthSummary = NetworkHealthSummary(),
    val hasSnapshot: Boolean = false,
    val isFromCache: Boolean = false,
    val lastRefreshMillis: Long? = null,
)

/**
 * Drives the local Wi-Fi diagnostics and network health screen.
 *
 * Everything here is 100% local: phone Wi-Fi link metrics, router snapshot
 * health analysis, and on-demand TCP RTT probing to the LAN router only.
 * Never contacts any external server and never polls in the background.
 */
class NetworkDiagnosticsViewModel(
    private val repository: RouterRepository,
    private val monitor: NetworkMonitor,
    private val linkProvider: WifiLinkInfoProvider?,
    private val latencyProber: RouterLatencyProber,
) : ViewModel() {

    private val _state = MutableStateFlow(NetworkDiagnosticsUiState())
    val state: StateFlow<NetworkDiagnosticsUiState> = _state.asStateFlow()

    private var activeProbeJob: Job? = null
    private var latestSnapshot: DeviceSnapshot? = null
    private var latestCustomNames: Map<String, String> = emptyMap()

    init {
        refreshLinkInfo()
        observeRouterState()
        observeNetworkStatus()
    }

    private fun observeRouterState() {
        viewModelScope.launch {
            repository.state.collect { repoState ->
                if (repoState.connection is ConnectionState.SessionExpired ||
                    repoState.connection is ConnectionState.Disconnected
                ) {
                    activeProbeJob?.cancel()
                    activeProbeJob = null
                    latestSnapshot = null
                    latestCustomNames = emptyMap()
                    _state.update { current ->
                        current.copy(
                            routerHost = null,
                            isProbingLatency = false,
                            hasSnapshot = false,
                            isFromCache = false,
                            lastRefreshMillis = null,
                            healthSummary = NetworkHealthAnalyzer.analyze(
                                snapshot = null,
                                customNames = emptyMap(),
                                wifiLink = current.wifiLink,
                                latency = current.latencyResult,
                                vpnPresent = current.vpnPresent,
                            ),
                        )
                    }
                } else {
                    latestSnapshot = repoState.snapshot
                    latestCustomNames = extractCustomNames(repository.deviceMetadata())
                    val host = repoState.host.takeIf { it.isNotBlank() }
                    _state.update { current ->
                        val resolvedHost = host ?: current.routerHost
                        current.copy(
                            routerHost = resolvedHost,
                            hasSnapshot = repoState.snapshot != null,
                            isFromCache = repoState.isShowingCachedSnapshot,
                            lastRefreshMillis = repoState.lastRefreshMillis,
                            healthSummary = NetworkHealthAnalyzer.analyze(
                                snapshot = latestSnapshot,
                                customNames = latestCustomNames,
                                wifiLink = current.wifiLink,
                                latency = current.latencyResult,
                                vpnPresent = current.vpnPresent,
                            ),
                        )
                    }
                }
            }
        }
    }

    private fun observeNetworkStatus() {
        viewModelScope.launch {
            monitor.observeStatus().collect { status ->
                val ok = status is LocalNetworkStatus.LocalWifi
                val gatewayHost = (status as? LocalNetworkStatus.LocalWifi)?.identity?.gateway
                val link = if (ok) linkProvider?.current() else null
                val vpn = runCatching { monitor.isVpnPresent() }.getOrDefault(false)

                if (!ok && activeProbeJob?.isActive == true) {
                    activeProbeJob?.cancel()
                    activeProbeJob = null
                }

                _state.update { current ->
                    current.copy(
                        isNetworkOk = ok,
                        vpnPresent = vpn,
                        wifiLink = link,
                        routerHost = current.routerHost ?: gatewayHost,
                        isProbingLatency = if (!ok) false else current.isProbingLatency,
                        latencyError = if (!ok && current.isProbingLatency) {
                            RouterLatencyError.NO_WIFI
                        } else {
                            current.latencyError
                        },
                        healthSummary = NetworkHealthAnalyzer.analyze(
                            snapshot = latestSnapshot,
                            customNames = latestCustomNames,
                            wifiLink = link,
                            latency = current.latencyResult,
                            vpnPresent = vpn,
                        ),
                    )
                }
            }
        }
    }

    /** Re-reads local Wi-Fi link info and VPN state on demand. */
    fun refreshLinkInfo() {
        val status = monitor.currentStatus()
        val ok = status is LocalNetworkStatus.LocalWifi
        val gatewayHost = (status as? LocalNetworkStatus.LocalWifi)?.identity?.gateway
        val link = if (ok) linkProvider?.current() else null
        val vpn = runCatching { monitor.isVpnPresent() }.getOrDefault(false)

        _state.update { current ->
            current.copy(
                isNetworkOk = ok,
                vpnPresent = vpn,
                wifiLink = link,
                routerHost = current.routerHost ?: gatewayHost,
                healthSummary = NetworkHealthAnalyzer.analyze(
                    snapshot = latestSnapshot,
                    customNames = latestCustomNames,
                    wifiLink = link,
                    latency = current.latencyResult,
                    vpnPresent = vpn,
                ),
            )
        }
    }

    /** Triggers a single-flight local latency probe sequence to the LAN router. */
    fun measureLatency() {
        if (activeProbeJob?.isActive == true) return

        refreshLinkInfo()
        val snapshotState = _state.value
        if (!snapshotState.isNetworkOk) {
            _state.update {
                it.copy(
                    isProbingLatency = false,
                    latencyError = RouterLatencyError.NO_WIFI,
                    latencyCancelled = false,
                )
            }
            return
        }

        val targetHost = snapshotState.routerHost?.trim().orEmpty()
        if (targetHost.isEmpty()) {
            _state.update {
                it.copy(
                    isProbingLatency = false,
                    latencyError = RouterLatencyError.NO_ROUTER_HOST,
                    latencyCancelled = false,
                )
            }
            return
        }

        _state.update {
            it.copy(
                isProbingLatency = true,
                latencyError = null,
                latencyCancelled = false,
            )
        }

        activeProbeJob = viewModelScope.launch {
            val outcome = latencyProber.measure(host = targetHost)
            _state.update { current ->
                when (outcome) {
                    is RouterLatencyOutcome.Success -> current.copy(
                        isProbingLatency = false,
                        latencyResult = outcome.result,
                        latencyError = null,
                        latencyCancelled = false,
                        healthSummary = NetworkHealthAnalyzer.analyze(
                            snapshot = latestSnapshot,
                            customNames = latestCustomNames,
                            wifiLink = current.wifiLink,
                            latency = outcome.result,
                            vpnPresent = current.vpnPresent,
                        ),
                    )
                    RouterLatencyOutcome.NoWifi -> current.copy(
                        isProbingLatency = false,
                        latencyError = RouterLatencyError.NO_WIFI,
                        latencyCancelled = false,
                    )
                    RouterLatencyOutcome.PermissionRequired -> current.copy(
                        isProbingLatency = false,
                        latencyError = RouterLatencyError.PERMISSION_REQUIRED,
                        latencyCancelled = false,
                    )
                    RouterLatencyOutcome.Unreachable -> current.copy(
                        isProbingLatency = false,
                        latencyError = RouterLatencyError.UNREACHABLE,
                        latencyCancelled = false,
                    )
                    RouterLatencyOutcome.Timeout -> current.copy(
                        isProbingLatency = false,
                        latencyError = RouterLatencyError.TIMEOUT,
                        latencyCancelled = false,
                    )
                    RouterLatencyOutcome.Cancelled -> current.copy(
                        isProbingLatency = false,
                        latencyCancelled = true,
                    )
                }
            }
        }
    }

    /** Cancels an active router latency probe cleanly. */
    fun cancelLatencyProbe() {
        val job = activeProbeJob ?: return
        if (job.isActive) {
            job.cancel()
            activeProbeJob = null
            _state.update {
                it.copy(
                    isProbingLatency = false,
                    latencyCancelled = true,
                )
            }
        }
    }

    override fun onCleared() {
        activeProbeJob?.cancel()
        activeProbeJob = null
        super.onCleared()
    }

    private fun extractCustomNames(metadata: Map<String, DeviceMetadata>): Map<String, String> =
        metadata.mapNotNull { (key, value) ->
            value.customName?.takeIf { it.isNotBlank() }?.let { key to it }
        }.toMap()
}
