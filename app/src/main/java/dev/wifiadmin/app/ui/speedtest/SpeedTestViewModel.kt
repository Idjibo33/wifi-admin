package dev.wifiadmin.app.ui.speedtest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.wifiadmin.app.data.LocalNetworkStatus
import dev.wifiadmin.app.data.NetworkMonitor
import dev.wifiadmin.app.data.speedtest.CancelReason
import dev.wifiadmin.app.data.speedtest.SpeedTestFailure
import dev.wifiadmin.app.data.speedtest.SpeedTestPhase
import dev.wifiadmin.app.data.speedtest.SpeedTestPolicy
import dev.wifiadmin.app.data.speedtest.SpeedTestPreferencesStorage
import dev.wifiadmin.app.data.speedtest.SpeedTestRepository
import dev.wifiadmin.app.data.speedtest.SpeedTestResult
import dev.wifiadmin.app.data.speedtest.SpeedTestState
import dev.wifiadmin.app.data.speedtest.WifiLinkInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The state of the speed test screen.
 *
 * There is no polling here: a test only starts on an explicit tap, only
 * one runs at a time, and leaving the screen cancels it.
 */
data class SpeedTestUiState(
    val phase: SpeedTestPhase? = null,
    val isRunning: Boolean = false,
    val isCancelled: Boolean = false,
    val currentMbps: Double? = null,
    val downloadMbps: Double? = null,
    val uploadMbps: Double? = null,
    val latencyMillis: Long? = null,
    val jitterMillis: Double? = null,
    val result: SpeedTestResult? = null,
    val failure: SpeedTestFailure? = SpeedTestFailure.Disabled,
    val wifiLink: WifiLinkInfo? = null,
    val hasConsented: Boolean = false,
    val showConsent: Boolean = false,
    val isNetworkOk: Boolean = true,
    val previousResult: SpeedTestResult? = null,
    val providerLabel: String? = null,
    val targetHost: String? = null,
    /** Effective caps, so consent and banner never overstate/understate them. */
    val caps: SpeedTestPolicy? = null,
) {
    val isDisabled: Boolean get() = failure is SpeedTestFailure.Disabled
}

/**
 * Drives the speed test screen.
 *
 * The ViewModel only delegates to [SpeedTestRepository]; it never opens a
 * socket itself. A network loss is observed and cancels the running test
 * without ever falling back to mobile data.
 */
class SpeedTestViewModel(
    private val repository: SpeedTestRepository,
    private val preferences: SpeedTestPreferencesStorage,
    private val monitor: NetworkMonitor,
    private val linkProvider: dev.wifiadmin.app.data.speedtest.WifiLinkInfoProvider? = null,
    private val providerLabel: String? = null,
    private val targetHost: String? = null,
    private val initiallyDisabled: Boolean = true,
) : ViewModel() {

    private var lastSavedResultAtMillis: Long? = null

    private val _state = MutableStateFlow(
        SpeedTestUiState(
            failure = if (initiallyDisabled) SpeedTestFailure.Disabled else null,
            providerLabel = providerLabel,
            targetHost = sanitizeHostLabel(targetHost) ?: extractTargetHost(providerLabel),
            caps = repository.caps,
        )
    )
    val state: StateFlow<SpeedTestUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.hasConsented.collect { consented ->
                _state.update { it.copy(hasConsented = consented) }
            }
        }
        viewModelScope.launch {
            preferences.history.collect { entries ->
                val latest = entries.firstOrNull()
                _state.update { current ->
                    if (current.result == null) current.copy(previousResult = latest) else current
                }
            }
        }
        viewModelScope.launch {
            repository.state.collect { repoState ->
                _state.update { current ->
                    when (repoState) {
                        SpeedTestState.Idle -> current.copy(isRunning = false)
                        is SpeedTestState.Running -> current.copy(
                            phase = repoState.phase,
                            isRunning = true,
                            isCancelled = false,
                            failure = null,
                            currentMbps = repoState.downloadMbps ?: repoState.uploadMbps,
                        )
                        is SpeedTestState.Done -> current.copy(
                            isRunning = false,
                            phase = null,
                            result = repoState.result,
                            previousResult = repoState.result,
                            downloadMbps = repoState.result.downloadMbps,
                            uploadMbps = repoState.result.uploadMbps,
                            latencyMillis = repoState.result.latencyMillis,
                            jitterMillis = repoState.result.jitterMillis,
                            currentMbps = repoState.result.downloadMbps,
                            wifiLink = repoState.result.wifiLink ?: current.wifiLink,
                            failure = null,
                            providerLabel = repoState.result.providerLabel,
                            targetHost = extractTargetHost(repoState.result.providerLabel) ?: current.targetHost,
                        )
                        SpeedTestState.Cancelled -> current.copy(
                            isRunning = false,
                            phase = null,
                            isCancelled = true,
                        )
                        is SpeedTestState.Failed -> current.copy(
                            isRunning = false,
                            phase = null,
                            failure = repoState.reason,
                        )
                    }
                }
                if (repoState is SpeedTestState.Done &&
                    lastSavedResultAtMillis != repoState.result.capturedAtWallMillis
                ) {
                    lastSavedResultAtMillis = repoState.result.capturedAtWallMillis
                    try {
                        preferences.saveResult(repoState.result)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Persistence failure must never crash or wipe the displayed result.
                    }
                }
            }
        }
        viewModelScope.launch {
            repository.watchNetworkLoss().collect { }
        }
        viewModelScope.launch {
            monitor.observeStatus().collect { status ->
                val ok = status is LocalNetworkStatus.LocalWifi
                val link = if (ok) linkProvider?.current() else null
                _state.update { current ->
                    current.copy(
                        isNetworkOk = ok,
                        wifiLink = if (ok) link else current.wifiLink,
                    )
                }
            }
        }
    }

    /** The user tapped "Lancer" — the only entry point of a test. */
    fun start() {
        if (!_state.value.hasConsented) {
            _state.update { it.copy(showConsent = true) }
            return
        }
        repository.start()
    }

    /** The user accepted the first-test consent. */
    fun acceptConsentAndStart() {
        viewModelScope.launch {
            preferences.setConsent(true)
            _state.update { it.copy(showConsent = false) }
            repository.start()
        }
    }

    fun dismissConsent() {
        _state.update { it.copy(showConsent = false) }
    }

    fun cancel() {
        repository.cancel(CancelReason.USER)
    }

    override fun onCleared() {
        repository.cancel()
        super.onCleared()
    }
}
