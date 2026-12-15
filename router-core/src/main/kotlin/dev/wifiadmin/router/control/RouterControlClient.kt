package dev.wifiadmin.router.control

import dev.wifiadmin.router.ZltRouterClient
import java.util.Base64

enum class WifiBand(val cmd: Int, val label: String) {
    BAND_24G(2, "2.4 GHz"),
    BAND_5G(211, "5 GHz"),
}

data class WifiBandUpdate(
    val enabled: Boolean? = null,
    val broadcastSsid: Boolean? = null,
    val ssid: String? = null,
    val password: String? = null,
    val authenticationType: String? = null,
) {
    override fun toString(): String =
        "WifiBandUpdate(enabled=$enabled, broadcastSsid=$broadcastSsid, ssid=$ssid, password=${if (password != null) "'***'" else "null"}, authenticationType=$authenticationType)"
}

/**
 * Controlled write client for Phase 2 router administration:
 * - F-17: Wi-Fi 2.4 GHz / 5 GHz edit (`cmd 2` / `cmd 211`, Read-Modify-Write + anti-lockout guard + CSRF `cmd 233`)
 * - F-18: Router reboot (`cmd 6`, `rebootType = 1`, zero retry on IOException)
 * - F-21: Router-side Ping & Traceroute (`cmd 168` + `cmd 204`)
 */
class RouterControlClient(
    private val routerClient: ZltRouterClient,
) {

    /**
     * Updates one Wi-Fi band using Read-Modify-Write.
     *
     * Refuses disabling the band if the other band is not confirmed enabled,
     * preventing total wireless lockout.
     */
    fun updateWifiBand(band: WifiBand, update: WifiBandUpdate): Boolean {
        val current = routerClient.readOnly(band.cmd, extra = mapOf("subcmd" to 0))
        if (!current.has("wifiOpen")) {
            throw IllegalStateException("Could not read current ${band.label} Wi-Fi configuration")
        }

        val targetEnabled = update.enabled ?: (current.optString("wifiOpen", "1") == "1")
        if (!targetEnabled) {
            val other = if (band == WifiBand.BAND_24G) WifiBand.BAND_5G else WifiBand.BAND_24G
            val otherReply = routerClient.readOnly(other.cmd, extra = mapOf("subcmd" to 0))
            val otherEnabled = otherReply.has("wifiOpen") && otherReply.optString("wifiOpen", "0") == "1"
            if (!otherEnabled) {
                throw IllegalStateException(
                    "Cannot disable ${band.label} while ${other.label} is not confirmed active (anti-lockout guard)"
                )
            }
        }

        val targetBroadcast = update.broadcastSsid ?: (current.optString("broadcast", "1") == "1")
        val targetSsidEncoded = if (update.ssid != null) {
            Base64.getEncoder().encodeToString(update.ssid.toByteArray(Charsets.UTF_8))
        } else {
            current.optString("ssid", "")
        }

        val payload = linkedMapOf<String, Any>(
            "subcmd" to 0,
            "wifiOpen" to if (targetEnabled) "1" else "0",
            "broadcast" to if (targetBroadcast) "1" else "0",
            "ssid" to targetSsidEncoded,
            "key" to (update.password ?: current.optString("key", "")),
            "authenticationType" to (update.authenticationType ?: current.optString("authenticationType", "2")),
        )
        if (current.has("wifiSames")) {
            payload["wifiSames"] = current.optString("wifiSames", "0")
        }

        val reply = routerClient.writeCommand(band.cmd, extra = payload, requireCsrfToken = true)
        return reply.optBoolean("success", false) ||
            reply.optString("message", "").equals("success", ignoreCase = true)
    }

    /**
     * Reboots the router (`POST cmd 6`, `rebootType = 1`).
     * Never retried on network failure (NFR-016).
     */
    fun reboot(): Boolean {
        val reply = routerClient.writeCommand(
            cmd = CMD_REBOOT,
            extra = mapOf("rebootType" to 1),
            requireCsrfToken = false,
        )
        return reply.optBoolean("success", false)
    }

    fun startPing(target: String, pingTimes: Int = 4) {
        val clean = target.trim()
        require(clean.isNotEmpty()) { "Target host or IP is required" }
        val reply = routerClient.writeCommand(
            cmd = CMD_NET_DIAG,
            extra = mapOf(
                "subcmd" to 0,
                "pingTimes" to pingTimes,
                "url" to clean,
                "wan_index" to "",
            ),
            requireCsrfToken = false,
        )
        if (!reply.optBoolean("success", false)) {
            throw IllegalStateException("Router refused to start ping")
        }
    }

    fun readPingOutput(): String {
        val raw = routerClient.readRawOnly(
            cmd = CMD_READ_FILE,
            extra = mapOf("url" to PING_OUTPUT_PATH, "subcmd" to CMD_NET_DIAG),
        ).trim()
        return if (raw.startsWith("{") && raw.contains("\"success\"")) "" else raw
    }

    fun stopPing() {
        routerClient.writeCommand(
            cmd = CMD_NET_DIAG,
            extra = mapOf(
                "subcmd" to 0,
                "pingTimes" to 0,
                "url" to "",
                "wan_index" to "",
            ),
            requireCsrfToken = false,
        )
    }

    fun startTraceroute(target: String) {
        val clean = target.trim()
        require(clean.isNotEmpty()) { "Target host or IP is required" }
        val reply = routerClient.writeCommand(
            cmd = CMD_NET_DIAG,
            extra = mapOf(
                "subcmd" to 2,
                "stopped" to "0",
                "port" to -1,
                "url" to clean,
                "wan_index" to "",
            ),
            requireCsrfToken = false,
        )
        if (!reply.optBoolean("success", false)) {
            throw IllegalStateException("Router refused to start traceroute")
        }
    }

    fun isTracerouteRunning(): Boolean {
        val reply = routerClient.readOnly(CMD_NET_DIAG, extra = mapOf("subcmd" to 2))
        return reply.optString("message", "0") == "1"
    }

    fun readTracerouteOutput(): String {
        val raw = routerClient.readRawOnly(
            cmd = CMD_READ_FILE,
            extra = mapOf("url" to TRACE_OUTPUT_PATH, "subcmd" to CMD_NET_DIAG),
        ).trim()
        return if (raw.startsWith("{") && raw.contains("\"success\"")) "" else raw
    }

    fun stopTraceroute() {
        routerClient.writeCommand(
            cmd = CMD_NET_DIAG,
            extra = mapOf(
                "subcmd" to 2,
                "stopped" to "1",
                "port" to -1,
                "url" to "",
                "wan_index" to "",
            ),
            requireCsrfToken = false,
        )
    }

    companion object {
        const val CMD_REBOOT = 6
        const val CMD_NET_DIAG = 168
        const val CMD_READ_FILE = 204
        private const val PING_OUTPUT_PATH = "/tmp/tzwww/pingrt"
        private const val TRACE_OUTPUT_PATH = "/tmp/tzwww/tracepathrt"
    }
}
