package dev.wifiadmin.app.data

import dev.wifiadmin.router.control.WifiBand
import dev.wifiadmin.router.control.WifiBandUpdate
import dev.wifiadmin.router.telemetry.CellAndBandLockStatus
import dev.wifiadmin.router.telemetry.CellularHardwareStatus
import dev.wifiadmin.router.telemetry.WanByteCounters
import dev.wifiadmin.router.telemetry.WanFlowStats
import dev.wifiadmin.router.telemetry.WifiRadiosConfig

/**
 * Application-level gateway for Phase 1 telemetry (read-only) and Phase 2
 * controlled router administration (Wi-Fi edit, reboot, ping/traceroute).
 */
interface RouterAdminGateway {
    suspend fun fetchWanBytes(): WanByteCounters?
    suspend fun fetchWanFlow(): WanFlowStats
    suspend fun fetchCellularAndHardware(): CellularHardwareStatus
    suspend fun fetchCellAndBandLock(): CellAndBandLockStatus
    suspend fun fetchWifiRadios(): WifiRadiosConfig

    suspend fun updateWifiBand(band: WifiBand, update: WifiBandUpdate): Boolean
    suspend fun reboot(): Boolean

    suspend fun startPing(target: String, pingTimes: Int = 4)
    suspend fun readPingOutput(): String
    suspend fun stopPing()

    suspend fun startTraceroute(target: String)
    suspend fun isTracerouteRunning(): Boolean
    suspend fun readTracerouteOutput(): String
    suspend fun stopTraceroute()
}
