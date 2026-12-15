package dev.wifiadmin.app.data.diagnostics

import dev.wifiadmin.app.data.DeviceIdentity
import dev.wifiadmin.app.data.DeviceMetadata
import dev.wifiadmin.router.DevicePresence
import dev.wifiadmin.router.DeviceSnapshot
import dev.wifiadmin.router.WifiBand

/** Qualitative rating of a Wi-Fi RSSI measurement (dBm). */
enum class SignalHealth {
    EXCELLENT,
    GOOD,
    FAIR,
    WEAK,
    UNKNOWN,
}

/** Qualitative rating of local LAN round-trip latency to the router. */
enum class LatencyHealth {
    EXCELLENT,
    GOOD,
    FAIR,
    POOR,
    UNKNOWN,
}

/** An active Wi-Fi device whose signal reported by the router is weak. */
data class WeakSignalDevice(
    val displayName: String,
    val routerName: String,
    val mac: String,
    val rssiDbm: Int,
    val bands: Set<WifiBand>,
    val txRateMbps: String?,
    val rxRateMbps: String?,
)

/** Actionable local diagnostic advisories derived strictly from observed data. */
sealed class HealthAdvisory {
    data object VpnActive : HealthAdvisory()
    data class WeakDevicesPresent(val count: Int) : HealthAdvisory()
    data object PhoneWeakSignal : HealthAdvisory()
    data object PhoneOn24GhzWith5GhzAvailable : HealthAdvisory()
    data class HighRouterLatency(val medianMillis: Long) : HealthAdvisory()
}

/** Aggregated local Wi-Fi & network health report. */
data class NetworkHealthSummary(
    val phoneLinkHealth: SignalHealth = SignalHealth.UNKNOWN,
    val latencyHealth: LatencyHealth = LatencyHealth.UNKNOWN,
    val band24Count: Int = 0,
    val band5Count: Int = 0,
    val activeWifiCount: Int = 0,
    val cabledCount: Int = 0,
    val weakSignalDevices: List<WeakSignalDevice> = emptyList(),
    val advisories: List<HealthAdvisory> = emptyList(),
)

/**
 * Pure JVM analyzer turning router snapshots, phone Wi-Fi link info, and local
 * router latency probes into a deterministic health summary.
 */
object NetworkHealthAnalyzer {

    /** RSSI below this threshold (in dBm) is considered weak for Wi-Fi. */
    const val WEAK_SIGNAL_THRESHOLD_DBM: Int = -75

    fun classifySignal(rssiDbm: Int?): SignalHealth = when {
        rssiDbm == null -> SignalHealth.UNKNOWN
        rssiDbm >= -55 -> SignalHealth.EXCELLENT
        rssiDbm >= -67 -> SignalHealth.GOOD
        rssiDbm >= WEAK_SIGNAL_THRESHOLD_DBM -> SignalHealth.FAIR
        else -> SignalHealth.WEAK
    }

    fun classifyLatency(medianMillis: Long?): LatencyHealth = when {
        medianMillis == null || medianMillis < 0 -> LatencyHealth.UNKNOWN
        medianMillis <= 5L -> LatencyHealth.EXCELLENT
        medianMillis <= 20L -> LatencyHealth.GOOD
        medianMillis <= 60L -> LatencyHealth.FAIR
        else -> LatencyHealth.POOR
    }

    fun analyze(
        snapshot: DeviceSnapshot?,
        customNames: Map<String, String> = emptyMap(),
        wifiLink: WifiLinkInfo? = null,
        latency: RouterLatencyProbeResult? = null,
        vpnPresent: Boolean = false,
    ): NetworkHealthSummary {
        val phoneHealth = classifySignal(wifiLink?.rssiDbm)
        val latencyHealth = classifyLatency(latency?.medianMillis)

        val devices = snapshot?.devices.orEmpty()
        val activeDevices = devices.filter { it.presence == DevicePresence.ACTIVE }
        val cabledCount = devices.count { it.presence == DevicePresence.CABLED }
        val band24Count = activeDevices.count { WifiBand.BAND_2_4_GHZ in it.bands }
        val band5Count = activeDevices.count { WifiBand.BAND_5_GHZ in it.bands }

        val weakDevices = activeDevices
            .mapNotNull { device ->
                val rssi = device.signal?.rssiDbm ?: return@mapNotNull null
                if (rssi >= WEAK_SIGNAL_THRESHOLD_DBM) return@mapNotNull null
                val key = DeviceIdentity.keyOf(device)
                val custom = key?.let { customNames[it] }?.takeIf { it.isNotBlank() }
                val fallbackName = device.name.trim()
                    .takeIf { !DeviceIdentity.isPlaceholderName(it) }
                    ?: DeviceMetadata.UNNAMED_DEVICE_LABEL
                WeakSignalDevice(
                    displayName = custom ?: fallbackName,
                    routerName = device.name,
                    mac = device.mac,
                    rssiDbm = rssi,
                    bands = device.bands,
                    txRateMbps = device.signal?.txRateMbps,
                    rxRateMbps = device.signal?.rxRateMbps,
                )
            }
            .sortedWith(compareBy<WeakSignalDevice> { it.rssiDbm }.thenBy { it.displayName.lowercase() })

        val advisories = buildList {
            if (vpnPresent) {
                add(HealthAdvisory.VpnActive)
            }
            if (phoneHealth == SignalHealth.WEAK) {
                add(HealthAdvisory.PhoneWeakSignal)
            }
            if (latencyHealth == LatencyHealth.POOR && latency?.medianMillis != null) {
                add(HealthAdvisory.HighRouterLatency(latency.medianMillis))
            }
            if (weakDevices.isNotEmpty()) {
                add(HealthAdvisory.WeakDevicesPresent(weakDevices.size))
            }
            if (wifiLink?.bandLabel == "2,4 GHz" && band5Count > 0 && phoneHealth in setOf(SignalHealth.EXCELLENT, SignalHealth.GOOD)) {
                add(HealthAdvisory.PhoneOn24GhzWith5GhzAvailable)
            }
        }

        return NetworkHealthSummary(
            phoneLinkHealth = phoneHealth,
            latencyHealth = latencyHealth,
            band24Count = band24Count,
            band5Count = band5Count,
            activeWifiCount = activeDevices.size,
            cabledCount = cabledCount,
            weakSignalDevices = weakDevices,
            advisories = advisories,
        )
    }
}
