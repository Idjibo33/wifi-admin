package dev.wifiadmin.app.ui.diagnostics

import dev.wifiadmin.app.data.diagnostics.HealthAdvisory
import dev.wifiadmin.app.data.diagnostics.LatencyHealth
import dev.wifiadmin.app.data.diagnostics.SignalHealth
import dev.wifiadmin.app.data.diagnostics.WifiLinkInfo
import dev.wifiadmin.router.WifiBand
import java.util.Locale

/** Pure presentation helpers for the Wi-Fi Diagnostics & Network Health screen. */
object NetworkDiagnosticsPresentation {

    fun signalHealthLabel(health: SignalHealth): String = when (health) {
        SignalHealth.EXCELLENT -> "Excellent"
        SignalHealth.GOOD -> "Bon"
        SignalHealth.FAIR -> "Moyen"
        SignalHealth.WEAK -> "Faible"
        SignalHealth.UNKNOWN -> "Indisponible"
    }

    fun latencyHealthLabel(health: LatencyHealth): String = when (health) {
        LatencyHealth.EXCELLENT -> "Excellente"
        LatencyHealth.GOOD -> "Bonne"
        LatencyHealth.FAIR -> "Moyenne"
        LatencyHealth.POOR -> "Élevée"
        LatencyHealth.UNKNOWN -> "Non mesurée"
    }

    fun latencyErrorMessage(error: RouterLatencyError): String = when (error) {
        RouterLatencyError.NO_WIFI ->
            "Connexion Wi-Fi locale requise pour mesurer la latence vers le routeur."
        RouterLatencyError.PERMISSION_REQUIRED ->
            "Autorisation d'accès au réseau local requise pour joindre le routeur."
        RouterLatencyError.NO_ROUTER_HOST ->
            "Adresse du routeur indisponible. Reconnectez-vous au Wi-Fi du routeur."
        RouterLatencyError.UNREACHABLE ->
            "Le routeur n'a pas répondu sur le réseau local."
        RouterLatencyError.TIMEOUT ->
            "Délai dépassé lors de la mesure de latence vers le routeur."
    }

    fun advisoryMessage(advisory: HealthAdvisory): String = when (advisory) {
        HealthAdvisory.VpnActive ->
            "Un VPN est actif sur cet appareil : il peut perturber l'accès au réseau local et augmenter la latence."
        HealthAdvisory.PhoneWeakSignal ->
            "Le signal Wi-Fi de cet appareil est faible (< -75 dBm). Rapprochez-vous du routeur pour améliorer la stabilité."
        is HealthAdvisory.HighRouterLatency ->
            "La latence locale vers le routeur est élevée (${advisory.medianMillis} ms) : vérifiez les interférences ou la charge Wi-Fi."
        is HealthAdvisory.WeakDevicesPresent ->
            if (advisory.count == 1) {
                "1 appareil actif présente un signal Wi-Fi faible (< -75 dBm)."
            } else {
                "${advisory.count} appareils actifs présentent un signal Wi-Fi faible (< -75 dBm)."
            }
        HealthAdvisory.PhoneOn24GhzWith5GhzAvailable ->
            "Cet appareil est connecté en 2,4 GHz alors que le routeur diffuse en 5 GHz. La bande 5 GHz offre un meilleur débit à courte portée."
    }

    fun formatLinkRate(link: WifiLinkInfo?): String {
        val speed = link?.linkSpeedMbps ?: return "Indisponible"
        return if (link.isLinkSpeedEstimate) {
            "~$speed Mbps (estimation)"
        } else {
            "$speed Mbps"
        }
    }

    fun formatJitter(jitterMillis: Double?): String =
        if (jitterMillis == null) "—" else String.format(Locale.FRANCE, "%.1f ms", jitterMillis)

    fun formatBands(bands: Set<WifiBand>): String {
        if (bands.isEmpty()) return "—"
        return bands.sortedBy { it.ordinal }.joinToString(" + ") { band ->
            when (band) {
                WifiBand.BAND_2_4_GHZ -> "2,4 GHz"
                WifiBand.BAND_5_GHZ -> "5 GHz"
            }
        }
    }
}
