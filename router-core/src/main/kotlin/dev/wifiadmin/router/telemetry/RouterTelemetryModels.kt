package dev.wifiadmin.router.telemetry

data class WanByteCounters(
    val rxBytes: Long,
    val txBytes: Long,
)

data class WanThroughput(
    val downloadMbps: Double,
    val uploadMbps: Double,
)

data class WanFlowStats(
    val downloadFlow: String,
    val uploadFlow: String,
    val monthlyTotalFlow: String,
)

data class CellularHardwareStatus(
    val networkType: String,
    val signalLevel: Int,
    val operator: String,
    val boardType: String,
    val iduType: String,
    val rsrp5g: String,
    val sinr5g: String,
    val rsrp4g: String,
    val sinr4g: String,
    val cpuUsagePercent: Double?,
    val temperature: String,
    val memoryUsage: String,
)

data class CellAndBandLockStatus(
    val servingPci4g: String,
    val servingFreq4g: String,
    val servingPci5g: String,
    val servingFreq5g: String,
    val currentBands4g: String,
    val currentBand5g: String,
    val lteLockEnabled: Boolean,
    val nrLockEnabled: Boolean,
    val bandLock4gEnabled: Boolean,
    val bandLock5gEnabled: Boolean,
)

data class WifiRadioBandConfig(
    val enabled: Boolean,
    val broadcastSsid: Boolean,
    val ssid: String,
    val password: String,
    val authenticationType: String,
    val channel: String,
) {
    /** Never leak Wi-Fi password in toString() / logs (NFR-017). */
    override fun toString(): String =
        "WifiRadioBandConfig(enabled=$enabled, broadcastSsid=$broadcastSsid, ssid='$ssid', password='***', authenticationType='$authenticationType', channel='$channel')"
}

data class WifiRadiosConfig(
    val band24g: WifiRadioBandConfig,
    val band5g: WifiRadioBandConfig,
)
