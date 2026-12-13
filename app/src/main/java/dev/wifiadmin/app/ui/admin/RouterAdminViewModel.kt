package dev.wifiadmin.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.wifiadmin.app.data.AppClock
import dev.wifiadmin.app.data.RouterAdminGateway
import dev.wifiadmin.router.control.WifiBand
import dev.wifiadmin.router.control.WifiBandUpdate
import dev.wifiadmin.router.telemetry.CellAndBandLockStatus
import dev.wifiadmin.router.telemetry.CellularHardwareStatus
import dev.wifiadmin.router.telemetry.WanFlowStats
import dev.wifiadmin.router.telemetry.WanThroughput
import dev.wifiadmin.router.telemetry.WanThroughputCalculator
import dev.wifiadmin.router.telemetry.WifiQrCodeFormatter
import dev.wifiadmin.router.telemetry.WifiRadiosConfig
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RouterAdminUiState(
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
    val throughput: WanThroughput? = null,
    val wanFlow: WanFlowStats? = null,
    val cellularHardware: CellularHardwareStatus? = null,
    val cellAndBandLock: CellAndBandLockStatus? = null,
    val wifiRadios: WifiRadiosConfig? = null,
    val qr24gPayload: String? = null,
    val qr5gPayload: String? = null,
    val isPingRunning: Boolean = false,
    val pingOutput: String = "",
    val isTraceRunning: Boolean = false,
    val traceOutput: String = "",
    val isRebooting: Boolean = false,
)

class RouterAdminViewModel(
    private val gateway: RouterAdminGateway,
    private val clock: AppClock,
) : ViewModel() {

    private val _uiState = MutableStateFlow(RouterAdminUiState())
    val uiState: StateFlow<RouterAdminUiState> = _uiState.asStateFlow()

    private val throughputCalculator = WanThroughputCalculator()
    private var diagJob: Job? = null

    fun refreshAll() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val wanBytes = runCatching { gateway.fetchWanBytes() }.getOrNull()
                val speed = wanBytes?.let { throughputCalculator.recordSample(it, clock.monotonicMillis()) }
                val flow = runCatching { gateway.fetchWanFlow() }.getOrNull()
                val cellHw = runCatching { gateway.fetchCellularAndHardware() }.getOrNull()
                val lock = runCatching { gateway.fetchCellAndBandLock() }.getOrNull()
                val radios = runCatching { gateway.fetchWifiRadios() }.getOrNull()

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        throughput = speed ?: it.throughput,
                        wanFlow = flow ?: it.wanFlow,
                        cellularHardware = cellHw ?: it.cellularHardware,
                        cellAndBandLock = lock ?: it.cellAndBandLock,
                        wifiRadios = radios ?: it.wifiRadios,
                        qr24gPayload = radios?.let { r -> WifiQrCodeFormatter.format(r.band24g) } ?: it.qr24gPayload,
                        qr5gPayload = radios?.let { r -> WifiQrCodeFormatter.format(r.band5g) } ?: it.qr5gPayload,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Impossible de charger la télémétrie du routeur",
                    )
                }
            }
        }
    }

    fun updateWifiBand(band: WifiBand, update: WifiBandUpdate) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null, statusMessage = null) }
            try {
                val ok = gateway.updateWifiBand(band, update)
                if (ok) {
                    val radios = runCatching { gateway.fetchWifiRadios() }.getOrNull()
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            statusMessage = "Configuration Wi-Fi ${band.label} enregistrée",
                            wifiRadios = radios ?: it.wifiRadios,
                            qr24gPayload = radios?.let { r -> WifiQrCodeFormatter.format(r.band24g) } ?: it.qr24gPayload,
                            qr5gPayload = radios?.let { r -> WifiQrCodeFormatter.format(r.band5g) } ?: it.qr5gPayload,
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = "Le routeur n'a pas confirmé la modification Wi-Fi ${band.label}",
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = e.message ?: "Erreur lors de la modification Wi-Fi",
                    )
                }
            }
        }
    }

    fun rebootRouter() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRebooting = true, errorMessage = null, statusMessage = null) }
            try {
                val ok = gateway.reboot()
                _uiState.update {
                    it.copy(
                        isRebooting = false,
                        statusMessage = if (ok) {
                            "Redémarrage du routeur lancé (reconnexion dans 1 à 2 min)"
                        } else {
                            "Le routeur a refusé la commande de redémarrage"
                        },
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isRebooting = false,
                        errorMessage = e.message ?: "Erreur lors du redémarrage du routeur",
                    )
                }
            }
        }
    }

    fun runPing(target: String, pingTimes: Int = 4) {
        diagJob?.cancel()
        diagJob = viewModelScope.launch {
            _uiState.update { it.copy(isPingRunning = true, pingOutput = "", errorMessage = null) }
            try {
                gateway.startPing(target, pingTimes)
                repeat(8) {
                    delay(1_000)
                    val out = gateway.readPingOutput()
                    if (out.isNotEmpty()) {
                        _uiState.update { s -> s.copy(pingOutput = out) }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message ?: "Erreur Ping") }
            } finally {
                _uiState.update { it.copy(isPingRunning = false) }
            }
        }
    }

    fun stopPing() {
        diagJob?.cancel()
        viewModelScope.launch {
            runCatching { gateway.stopPing() }
            _uiState.update { it.copy(isPingRunning = false) }
        }
    }

    fun runTraceroute(target: String) {
        diagJob?.cancel()
        diagJob = viewModelScope.launch {
            _uiState.update { it.copy(isTraceRunning = true, traceOutput = "", errorMessage = null) }
            try {
                gateway.startTraceroute(target)
                repeat(12) {
                    delay(1_000)
                    val out = gateway.readTracerouteOutput()
                    if (out.isNotEmpty()) {
                        _uiState.update { s -> s.copy(traceOutput = out) }
                    }
                    if (!gateway.isTracerouteRunning() && out.isNotEmpty()) return@launch
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = e.message ?: "Erreur Traceroute") }
            } finally {
                _uiState.update { it.copy(isTraceRunning = false) }
            }
        }
    }

    fun stopTraceroute() {
        diagJob?.cancel()
        viewModelScope.launch {
            runCatching { gateway.stopTraceroute() }
            _uiState.update { it.copy(isTraceRunning = false) }
        }
    }

    override fun onCleared() {
        diagJob?.cancel()
        super.onCleared()
    }
}
