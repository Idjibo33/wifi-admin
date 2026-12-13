package dev.wifiadmin.router.telemetry

/**
 * Formats a standard Wi-Fi QR code payload (`WIFI:T:...;S:...;P:...;;`)
 * 100% locally with zero external calls (F-23).
 */
object WifiQrCodeFormatter {

    fun format(band: WifiRadioBandConfig): String {
        val security = if (band.password.isEmpty() || band.authenticationType == "0") "nopass" else "WPA"
        val escapedSsid = escape(band.ssid)
        val escapedPass = if (security == "nopass") "" else escape(band.password)
        val hiddenPart = if (!band.broadcastSsid) "H:true;" else ""
        return "WIFI:T:$security;S:$escapedSsid;P:$escapedPass;$hiddenPart;"
    }

    private fun escape(value: String): String = buildString(value.length) {
        for (ch in value) {
            if (ch == '\\' || ch == ';' || ch == ',' || ch == '"' || ch == ':') {
                append('\\')
            }
            append(ch)
        }
    }
}
