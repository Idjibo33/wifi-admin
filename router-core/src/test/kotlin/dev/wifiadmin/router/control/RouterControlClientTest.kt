package dev.wifiadmin.router.control

import dev.wifiadmin.router.RouterNetworkException
import dev.wifiadmin.router.RouterSettings
import dev.wifiadmin.router.RouterTransport
import dev.wifiadmin.router.ZltRouterClient
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.util.Base64

class RouterControlClientTest {

    private val settings = object : RouterSettings {
        override val routerHost = "192.168.1.1"
        override val username = "admin"
        override val password = "secret"
    }

    @Test
    fun `write gate rejects commands outside write allowlist before any network call`() {
        val transport = RecordingControlTransport()
        val client = ZltRouterClient(settings, transport)

        for (forbidden in listOf(20, 23, 223, 278, 999)) {
            try {
                client.writeCommand(forbidden)
                fail("cmd $forbidden must be rejected by write gate")
            } catch (_: IllegalArgumentException) {
                // expected
            }
        }
        assertTrue(transport.requests.isEmpty())
    }

    @Test
    fun `reboot sends POST cmd 6 with rebootType 1 and never retries on IOException`() {
        val transport = RecordingControlTransport(failOnCmd = 6)
        val control = RouterControlClient(ZltRouterClient(settings, transport))

        try {
            control.reboot()
            fail("Expected RouterNetworkException")
        } catch (_: RouterNetworkException) {
            // expected
        }

        val rebootCalls = transport.requests.filter { it.getInt("cmd") == 6 }
        assertEquals("NFR-016: write command must NEVER be retried on IOException", 1, rebootCalls.size)
        assertEquals("POST", rebootCalls.first().getString("method"))
        assertEquals(1, rebootCalls.first().getInt("rebootType"))
    }

    @Test
    fun `updating wifi 24g performs read-modify-write with base64 ssid and fresh csrf token`() {
        val oldSsid = Base64.getEncoder().encodeToString("OldNet".toByteArray(Charsets.UTF_8))
        val transport = RecordingControlTransport(
            getReplies = mapOf(
                2 to """{"success":true,"wifiOpen":"1","broadcast":"1","ssid":"$oldSsid","key":"OldPass","authenticationType":"2","wifiSames":"0"}""",
                233 to """{"success":true,"token":"csrf-xyz"}""",
            ),
            postReplies = mapOf(
                2 to """{"success":true,"message":"success"}""",
            ),
        )
        val control = RouterControlClient(ZltRouterClient(settings, transport))

        val ok = control.updateWifiBand(
            band = WifiBand.BAND_24G,
            update = WifiBandUpdate(ssid = "NewNet", password = "NewPass123"),
        )
        assertTrue(ok)

        val postReq = transport.requests.first { it.getInt("cmd") == 2 && it.getString("method") == "POST" }
        assertEquals(0, postReq.getInt("subcmd"))
        assertEquals("1", postReq.getString("wifiOpen"))
        assertEquals("1", postReq.getString("broadcast"))
        assertEquals(
            Base64.getEncoder().encodeToString("NewNet".toByteArray(Charsets.UTF_8)),
            postReq.getString("ssid"),
        )
        assertEquals("NewPass123", postReq.getString("key"))
        assertEquals("2", postReq.getString("authenticationType"))
        assertEquals("0", postReq.getString("wifiSames"))
        assertEquals("csrf-xyz", postReq.getString("token"))
    }

    @Test
    fun `disabling 24g is refused when 5g is already off to prevent total lockout`() {
        val transport = RecordingControlTransport(
            getReplies = mapOf(
                2 to """{"success":true,"wifiOpen":"1","broadcast":"1","ssid":"QQ==","key":"Pass","authenticationType":"2"}""",
                211 to """{"success":true,"wifiOpen":"0","broadcast":"1","ssid":"Qg==","key":"Pass","authenticationType":"2"}""",
            ),
        )
        val control = RouterControlClient(ZltRouterClient(settings, transport))

        try {
            control.updateWifiBand(WifiBand.BAND_24G, WifiBandUpdate(enabled = false))
            fail("Must refuse disabling the last active Wi-Fi band")
        } catch (_: IllegalStateException) {
            // expected
        }

        val posts = transport.requests.filter { it.getString("method") == "POST" && it.getInt("cmd") != 100 }
        assertTrue("No POST must be sent when anti-lockout guard triggers", posts.isEmpty())
    }

    @Test
    fun `ping and traceroute start, read raw output from cmd 204, and stop cleanly`() {
        val transport = RecordingControlTransport(
            getReplies = mapOf(
                168 to """{"success":true,"message":"1"}""",
            ),
            postReplies = mapOf(
                168 to """{"success":true}""",
            ),
            rawReplies = mapOf(
                "/tmp/tzwww/pingrt" to "PING 8.8.8.8: 56 data bytes\n64 bytes from 8.8.8.8: seq=0 time=12.3 ms",
                "/tmp/tzwww/tracepathrt" to " 1: 192.168.1.1  1.2ms",
            ),
        )
        val control = RouterControlClient(ZltRouterClient(settings, transport))

        control.startPing("8.8.8.8", pingTimes = 4)
        val pingOut = control.readPingOutput()
        assertTrue(pingOut.contains("PING 8.8.8.8"))
        control.stopPing()

        control.startTraceroute("1.1.1.1")
        assertTrue(control.isTracerouteRunning())
        val traceOut = control.readTracerouteOutput()
        assertTrue(traceOut.contains("192.168.1.1"))
        control.stopTraceroute()

        val startPingReq = transport.requests.first {
            it.getInt("cmd") == 168 && it.getString("method") == "POST" && it.getInt("subcmd") == 0 && it.getInt("pingTimes") == 4
        }
        assertEquals("8.8.8.8", startPingReq.getString("url"))

        val stopTraceReq = transport.requests.first {
            it.getInt("cmd") == 168 && it.getString("method") == "POST" && it.getInt("subcmd") == 2 && it.optString("stopped") == "1"
        }
        assertFalse(stopTraceReq.getString("url").isNotEmpty())
    }
}

private class RecordingControlTransport(
    private val getReplies: Map<Int, String> = emptyMap(),
    private val postReplies: Map<Int, String> = emptyMap(),
    private val rawReplies: Map<String, String> = emptyMap(),
    private val failOnCmd: Int? = null,
) : RouterTransport {
    val requests = mutableListOf<JSONObject>()

    override fun post(url: String, body: String, timeoutSeconds: Long): String {
        val json = JSONObject(body)
        requests.add(json)
        val cmd = json.getInt("cmd")
        if (cmd == failOnCmd && json.getString("method") == "POST") {
            throw IOException("Simulated network drop during write")
        }
        return when (cmd) {
            232 -> """{"success":true,"token":"login-tok"}"""
            100 -> """{"success":true,"sessionId":"sess-ctrl","message":"success"}"""
            204 -> rawReplies[json.optString("url", "")] ?: ""
            else -> {
                if (json.getString("method") == "POST") {
                    postReplies[cmd] ?: """{"success":true}"""
                } else {
                    getReplies[cmd] ?: """{"success":true}"""
                }
            }
        }
    }
}
