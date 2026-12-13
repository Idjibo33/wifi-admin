package dev.wifiadmin.router.telemetry

import dev.wifiadmin.router.RouterSettings
import dev.wifiadmin.router.RouterTransport
import dev.wifiadmin.router.ZltRouterClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WanTelemetryTest {

    @Test
    fun `first sample establishes baseline and returns null throughput`() {
        val calc = WanThroughputCalculator()
        val speed = calc.recordSample(WanByteCounters(rxBytes = 1_000_000L, txBytes = 500_000L), elapsedMs = 1_000L)
        assertNull(speed)
    }

    @Test
    fun `second sample computes download and upload mbps from byte deltas`() {
        val calc = WanThroughputCalculator()
        calc.recordSample(WanByteCounters(rxBytes = 1_000_000L, txBytes = 500_000L), elapsedMs = 1_000L)

        // +1_250_000 bytes in 1.0 s = 10.0 Mbps DL; +250_000 bytes in 1.0 s = 2.0 Mbps UL
        val speed = calc.recordSample(WanByteCounters(rxBytes = 2_250_000L, txBytes = 750_000L), elapsedMs = 2_000L)
        assertNotNull(speed)
        assertEquals(10.0, speed!!.downloadMbps, 0.01)
        assertEquals(2.0, speed.uploadMbps, 0.01)
    }

    @Test
    fun `negative delta after router reboot returns null and resets baseline`() {
        val calc = WanThroughputCalculator()
        calc.recordSample(WanByteCounters(rxBytes = 5_000_000L, txBytes = 2_000_000L), elapsedMs = 1_000L)

        // Counter reset (reboot)
        val afterReboot = calc.recordSample(WanByteCounters(rxBytes = 100_000L, txBytes = 50_000L), elapsedMs = 2_000L)
        assertNull(afterReboot)

        // Next sample uses the post-reboot baseline
        val next = calc.recordSample(WanByteCounters(rxBytes = 350_000L, txBytes = 175_000L), elapsedMs = 3_000L)
        assertNotNull(next)
        assertEquals(2.0, next!!.downloadMbps, 0.01)
        assertEquals(1.0, next.uploadMbps, 0.01)
    }

    @Test
    fun `fetches wan byte counters from cmd 18 and flow totals from cmd 401`() {
        val transport = StubTelemetryTransport(
            mapOf(
                18 to """{"success":true,"rxBytes":"987654321","txBytes":"123456789"}""",
                401 to """{"success":true,"flow_dl":"12.4 GB","flow_ul":"3.1 GB","mon_total_flow":"15.5 GB"}""",
            )
        )
        val settings = object : RouterSettings {
            override val routerHost = "192.168.1.1"
            override val username = "admin"
            override val password = "secret"
        }
        val client = ZltRouterClient(settings, transport)
        val telemetry = RouterTelemetryClient(client)

        val counters = telemetry.fetchWanBytes()
        assertEquals(WanByteCounters(rxBytes = 987_654_321L, txBytes = 123_456_789L), counters)

        val flow = telemetry.fetchWanFlow()
        assertEquals("12.4 GB", flow.downloadFlow)
        assertEquals("3.1 GB", flow.uploadFlow)
        assertEquals("15.5 GB", flow.monthlyTotalFlow)
    }
}

internal class StubTelemetryTransport(
    private val replies: Map<Int, String>,
) : RouterTransport {
    override fun post(url: String, body: String, timeoutSeconds: Long): String {
        val cmd = JSONObject(body).getInt("cmd")
        return when (cmd) {
            232 -> """{"success":true,"token":"tok123"}"""
            100 -> """{"success":true,"sessionId":"sess123","message":"success"}"""
            else -> replies[cmd] ?: """{"success":false,"message":"UNEXPECTED_CMD_$cmd"}"""
        }
    }
}
