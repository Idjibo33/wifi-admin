package dev.wifiadmin.router.telemetry

import dev.wifiadmin.router.RouterSettings
import dev.wifiadmin.router.ZltRouterClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class WifiRadioReadAndQrTest {

    private val settings = object : RouterSettings {
        override val routerHost = "192.168.1.1"
        override val username = "admin"
        override val password = "secret"
    }

    @Test
    fun `reads 24g and 5g wifi radio config from cmd 2 and cmd 211 with base64 ssid decoding`() {
        val ssid24B64 = Base64.getEncoder().encodeToString("Maison-2.4G".toByteArray(Charsets.UTF_8))
        val ssid5B64 = Base64.getEncoder().encodeToString("Maison-5G".toByteArray(Charsets.UTF_8))

        val transport = StubTelemetryTransport(
            mapOf(
                2 to """{"success":true,"wifiOpen":"1","broadcast":"1","ssid":"$ssid24B64","key":"Pass24!","authenticationType":"2","wifi24Channel":"6"}""",
                211 to """{"success":true,"wifiOpen":"0","broadcast":"0","ssid":"$ssid5B64","key":"Pass5!","authenticationType":"2","wifi5Channel":"36"}""",
            )
        )
        val telemetry = RouterTelemetryClient(ZltRouterClient(settings, transport))

        val radios = telemetry.fetchWifiRadios()
        assertTrue(radios.band24g.enabled)
        assertTrue(radios.band24g.broadcastSsid)
        assertEquals("Maison-2.4G", radios.band24g.ssid)
        assertEquals("Pass24!", radios.band24g.password)
        assertEquals("6", radios.band24g.channel)

        assertFalse(radios.band5g.enabled)
        assertFalse(radios.band5g.broadcastSsid)
        assertEquals("Maison-5G", radios.band5g.ssid)
        assertEquals("Pass5!", radios.band5g.password)
        assertEquals("36", radios.band5g.channel)
    }

    @Test
    fun `formats standard wifi qr code payload with proper escaping`() {
        val band = WifiRadioBandConfig(
            enabled = true,
            broadcastSsid = true,
            ssid = "Mon;Wifi:Test",
            password = "Sec\"ret\\123",
            authenticationType = "2",
            channel = "6",
        )
        assertEquals(
            """WIFI:T:WPA;S:Mon\;Wifi\:Test;P:Sec\"ret\\123;;""",
            WifiQrCodeFormatter.format(band),
        )
    }

    @Test
    fun `formats hidden open network qr code payload`() {
        val band = WifiRadioBandConfig(
            enabled = true,
            broadcastSsid = false,
            ssid = "Invite",
            password = "",
            authenticationType = "0",
            channel = "1",
        )
        assertEquals(
            "WIFI:T:nopass;S:Invite;P:;H:true;;",
            WifiQrCodeFormatter.format(band),
        )
    }
}
