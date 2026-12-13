package dev.wifiadmin.router.telemetry

import dev.wifiadmin.router.ZltRouterClient
import org.json.JSONObject
import java.util.Base64

/**
 * Read-only telemetry client built on top of [ZltRouterClient].
 *
 * Uses only allowlisted `GET` commands (`2`, `18`, `113`, `160`, `161`, `211`,
 * `401`, `1018`) and never mutates router state.
 */
class RouterTelemetryClient(
    private val routerClient: ZltRouterClient,
) {

    fun fetchWanBytes(): WanByteCounters? {
        val reply = routerClient.readOnly(CMD_WAN_BYTES)
        val rx = reply.optString("rxBytes", "").trim().toLongOrNull() ?: return null
        val tx = reply.optString("txBytes", "").trim().toLongOrNull() ?: return null
        if (rx == 0L && tx == 0L) return null
        return WanByteCounters(rxBytes = rx, txBytes = tx)
    }

    fun fetchWanFlow(): WanFlowStats {
        val reply = routerClient.readOnly(CMD_DASHBOARD_FLOW)
        return WanFlowStats(
            downloadFlow = reply.optString("flow_dl", "").trim(),
            uploadFlow = reply.optString("flow_ul", "").trim(),
            monthlyTotalFlow = reply.optString("mon_total_flow", "").trim(),
        )
    }

    fun fetchCellularAndHardware(): CellularHardwareStatus {
        val sys = routerClient.readOnly(CMD_SYS_STATUS)
        val dash = routerClient.readOnly(CMD_DASHBOARD_FLOW)
        val chart = routerClient.readOnly(CMD_HARDWARE_CHART)
        val latest = extractLatestChartEntry(chart)

        return CellularHardwareStatus(
            networkType = sys.optString("network_type_str", "").ifBlank { dash.optString("network_type_str", "") }.trim(),
            signalLevel = sys.optString("signal_lvl", "").toIntOrNull()
                ?: dash.optString("signal_lvl", "").toIntOrNull()
                ?: 0,
            operator = dash.optString("network_operator", "").trim(),
            boardType = sys.optString("board_type", "").trim(),
            iduType = sys.optString("idu_dev_type", "").trim(),
            rsrp5g = latest.optString("rsrp_5g", "").ifBlank { dash.optString("RSRP_5G", "") }.trim(),
            sinr5g = latest.optString("sinr_5g", "").trim(),
            rsrp4g = latest.optString("rsrp_4g", "").ifBlank { dash.optString("RSRP", "") }.trim(),
            sinr4g = latest.optString("sinr_4g", "").trim(),
            cpuUsagePercent = latest.optString("cpu_usage", "").trim().toDoubleOrNull(),
            temperature = latest.optString("temperature", "").trim(),
            memoryUsage = latest.optString("memory", "").trim(),
        )
    }

    fun fetchCellAndBandLock(): CellAndBandLockStatus {
        val cell = routerClient.readOnly(CMD_CELL_LOCK)
        val band = routerClient.readOnly(CMD_BAND_LOCK)

        return CellAndBandLockStatus(
            servingPci4g = cell.optString("PCI", "").trim(),
            servingFreq4g = cell.optString("FREQ", "").trim(),
            servingPci5g = cell.optString("PCI_5G", "").trim(),
            servingFreq5g = cell.optString("FREQ_5G", "").trim(),
            currentBands4g = cell.optString("current_band", "").trim(),
            currentBand5g = cell.optString("current_band_5g", "").trim(),
            lteLockEnabled = isTruthy(cell.optString("lte_lock_sw", "")),
            nrLockEnabled = isTruthy(cell.optString("nr_lock_sw", "")),
            bandLock4gEnabled = isTruthy(band.optString("band_4g_switch", "")),
            bandLock5gEnabled = isTruthy(band.optString("band_5g_switch", "")),
        )
    }

    fun fetchWifiRadios(): WifiRadiosConfig {
        val res24 = routerClient.readOnly(CMD_WIFI_24G_CONFIG, extra = mapOf("subcmd" to 0))
        val res5 = routerClient.readOnly(CMD_WIFI_5G_CONFIG, extra = mapOf("subcmd" to 0))
        return WifiRadiosConfig(
            band24g = parseWifiBand(res24, channelKey = "wifi24Channel"),
            band5g = parseWifiBand(res5, channelKey = "wifi5Channel"),
        )
    }

    private fun parseWifiBand(reply: JSONObject, channelKey: String): WifiRadioBandConfig =
        WifiRadioBandConfig(
            enabled = isTruthy(reply.optString("wifiOpen", "0")),
            broadcastSsid = isTruthy(reply.optString("broadcast", "1")),
            ssid = decodeBase64Ssid(reply.optString("ssid", "")),
            password = reply.optString("key", ""),
            authenticationType = reply.optString("authenticationType", "").trim(),
            channel = reply.optString(channelKey, "").trim(),
        )

    private fun decodeBase64Ssid(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return try {
            String(Base64.getDecoder().decode(trimmed), Charsets.UTF_8)
        } catch (_: IllegalArgumentException) {
            trimmed
        }
    }

    private fun extractLatestChartEntry(chart: JSONObject): JSONObject {
        val arr = chart.optJSONArray("device_info") ?: return JSONObject()
        if (arr.length() == 0) return JSONObject()
        return arr.optJSONObject(arr.length() - 1) ?: JSONObject()
    }

    private fun isTruthy(value: String): Boolean =
        value.trim().lowercase() in setOf("1", "true")

    companion object {
        const val CMD_WIFI_24G_CONFIG = 2
        const val CMD_WAN_BYTES = 18
        const val CMD_SYS_STATUS = 113
        const val CMD_CELL_LOCK = 160
        const val CMD_BAND_LOCK = 161
        const val CMD_WIFI_5G_CONFIG = 211
        const val CMD_DASHBOARD_FLOW = 401
        const val CMD_HARDWARE_CHART = 1018
    }
}
