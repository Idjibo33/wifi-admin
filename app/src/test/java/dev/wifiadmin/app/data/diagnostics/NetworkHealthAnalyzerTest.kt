package dev.wifiadmin.app.data.diagnostics

import dev.wifiadmin.router.DevicePresence
import dev.wifiadmin.router.DeviceSignal
import dev.wifiadmin.router.DeviceSnapshot
import dev.wifiadmin.router.RouterDevice
import dev.wifiadmin.router.WifiBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkHealthAnalyzerTest {

    @Test
    fun `classifySignal maps RSSI thresholds accurately`() {
        assertEquals(SignalHealth.UNKNOWN, NetworkHealthAnalyzer.classifySignal(null))
        assertEquals(SignalHealth.EXCELLENT, NetworkHealthAnalyzer.classifySignal(-45))
        assertEquals(SignalHealth.EXCELLENT, NetworkHealthAnalyzer.classifySignal(-55))
        assertEquals(SignalHealth.GOOD, NetworkHealthAnalyzer.classifySignal(-56))
        assertEquals(SignalHealth.GOOD, NetworkHealthAnalyzer.classifySignal(-67))
        assertEquals(SignalHealth.FAIR, NetworkHealthAnalyzer.classifySignal(-68))
        assertEquals(SignalHealth.FAIR, NetworkHealthAnalyzer.classifySignal(-75))
        assertEquals(SignalHealth.WEAK, NetworkHealthAnalyzer.classifySignal(-76))
        assertEquals(SignalHealth.WEAK, NetworkHealthAnalyzer.classifySignal(-90))
    }

    @Test
    fun `classifyLatency maps local router RTT thresholds accurately`() {
        assertEquals(LatencyHealth.UNKNOWN, NetworkHealthAnalyzer.classifyLatency(null))
        assertEquals(LatencyHealth.UNKNOWN, NetworkHealthAnalyzer.classifyLatency(-1))
        assertEquals(LatencyHealth.EXCELLENT, NetworkHealthAnalyzer.classifyLatency(1))
        assertEquals(LatencyHealth.EXCELLENT, NetworkHealthAnalyzer.classifyLatency(5))
        assertEquals(LatencyHealth.GOOD, NetworkHealthAnalyzer.classifyLatency(6))
        assertEquals(LatencyHealth.GOOD, NetworkHealthAnalyzer.classifyLatency(20))
        assertEquals(LatencyHealth.FAIR, NetworkHealthAnalyzer.classifyLatency(21))
        assertEquals(LatencyHealth.FAIR, NetworkHealthAnalyzer.classifyLatency(60))
        assertEquals(LatencyHealth.POOR, NetworkHealthAnalyzer.classifyLatency(61))
    }

    @Test
    fun `analyze detects weak active Wi-Fi devices with custom names and sorts weakest first`() {
        val snapshot = DeviceSnapshot(
            devices = listOf(
                device(mac = "AA:BB:CC:DD:EE:01", name = "Phone", rssi = -62, bands = setOf(WifiBand.BAND_5_GHZ)),
                device(mac = "AA:BB:CC:DD:EE:02", name = "Cam-Salon", rssi = -78, bands = setOf(WifiBand.BAND_2_4_GHZ)),
                device(mac = "AA:BB:CC:DD:EE:03", name = "TV-Chambre", rssi = -84, bands = setOf(WifiBand.BAND_2_4_GHZ)),
                device(
                    mac = "AA:BB:CC:DD:EE:04",
                    name = "Old-Stale",
                    rssi = -88,
                    bands = setOf(WifiBand.BAND_2_4_GHZ),
                    presence = DevicePresence.STALE,
                ),
                device(
                    mac = "AA:BB:CC:DD:EE:05",
                    name = "Desktop-LAN",
                    rssi = null,
                    bands = emptySet(),
                    presence = DevicePresence.CABLED,
                ),
            )
        )

        val summary = NetworkHealthAnalyzer.analyze(
            snapshot = snapshot,
            customNames = mapOf("aa:bb:cc:dd:ee:03" to "Télévision du fond"),
            wifiLink = WifiLinkInfo(
                linkSpeedMbps = 144,
                rssiDbm = -58,
                frequencyMhz = 2437,
                bandLabel = "2,4 GHz",
                wifiStandard = "Wi-Fi 5 (802.11ac)",
            ),
            latency = RouterLatencyProbeResult(
                host = "192.168.1.1",
                medianMillis = 75L,
                minMillis = 60L,
                maxMillis = 90L,
                jitterMillis = 12.5,
                successfulProbes = 5,
                totalProbes = 5,
                measuredAtMillis = 1_000L,
            ),
            vpnPresent = true,
        )

        assertEquals(SignalHealth.GOOD, summary.phoneLinkHealth)
        assertEquals(LatencyHealth.POOR, summary.latencyHealth)
        assertEquals(3, summary.activeWifiCount)
        assertEquals(2, summary.band24Count)
        assertEquals(1, summary.band5Count)
        assertEquals(1, summary.cabledCount)

        assertEquals(2, summary.weakSignalDevices.size)
        assertEquals("Télévision du fond", summary.weakSignalDevices[0].displayName)
        assertEquals(-84, summary.weakSignalDevices[0].rssiDbm)
        assertEquals("Cam-Salon", summary.weakSignalDevices[1].displayName)
        assertEquals(-78, summary.weakSignalDevices[1].rssiDbm)

        assertTrue(HealthAdvisory.VpnActive in summary.advisories)
        assertTrue(HealthAdvisory.HighRouterLatency(75L) in summary.advisories)
        assertTrue(HealthAdvisory.WeakDevicesPresent(2) in summary.advisories)
        assertTrue(HealthAdvisory.PhoneOn24GhzWith5GhzAvailable in summary.advisories)
    }

    @Test
    fun `analyze handles null snapshot and weak phone signal gracefully`() {
        val summary = NetworkHealthAnalyzer.analyze(
            snapshot = null,
            wifiLink = WifiLinkInfo(
                linkSpeedMbps = 54,
                rssiDbm = -82,
                frequencyMhz = 5180,
                bandLabel = "5 GHz",
                wifiStandard = "Wi-Fi 5 (802.11ac)",
            ),
        )

        assertEquals(SignalHealth.WEAK, summary.phoneLinkHealth)
        assertEquals(LatencyHealth.UNKNOWN, summary.latencyHealth)
        assertEquals(0, summary.activeWifiCount)
        assertTrue(summary.weakSignalDevices.isEmpty())
        assertEquals(listOf(HealthAdvisory.PhoneWeakSignal), summary.advisories)
    }

    private fun device(
        mac: String,
        name: String,
        rssi: Int?,
        bands: Set<WifiBand>,
        presence: DevicePresence = DevicePresence.ACTIVE,
    ) = RouterDevice(
        mac = mac,
        ip = "192.168.1.10",
        name = name,
        bands = bands,
        signal = rssi?.let { DeviceSignal(rssiDbm = it, txRateMbps = "72 Mbps", rxRateMbps = "65 Mbps", ssid = "Home") },
        interfaceName = "wl0",
        leaseExpiry = null,
        ipv6 = null,
        presence = presence,
    )
}
