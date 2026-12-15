package dev.wifiadmin.router.telemetry

import dev.wifiadmin.router.RouterSettings
import dev.wifiadmin.router.ZltRouterClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CellularHardwareLockTest {

    private val settings = object : RouterSettings {
        override val routerHost = "192.168.1.1"
        override val username = "admin"
        override val password = "secret"
    }

    @Test
    fun `fetches cellular and hardware telemetry from cmd 113 and cmd 1018`() {
        val transport = StubTelemetryTransport(
            mapOf(
                113 to """{"success":true,"network_type_str":"5G(NSA)","signal_lvl":"4","board_type":"ZLT X17M","idu_dev_type":"ZLT W304VA PRO"}""",
                401 to """{"success":true,"network_operator":"Airtel","RSRP_5G":"-84","RSRP":"-91"}""",
                1018 to """{"success":true,"device_info":[{"cpu_usage":"12.5","temperature":"48","memory":"42%","rsrp_5g":"-82","sinr_5g":"19","rsrp_4g":"-90","sinr_4g":"14"}]}""",
            )
        )
        val telemetry = RouterTelemetryClient(ZltRouterClient(settings, transport))

        val status = telemetry.fetchCellularAndHardware()
        assertEquals("5G(NSA)", status.networkType)
        assertEquals(4, status.signalLevel)
        assertEquals("Airtel", status.operator)
        assertEquals("ZLT X17M", status.boardType)
        assertEquals("ZLT W304VA PRO", status.iduType)
        assertEquals("-82", status.rsrp5g)
        assertEquals("19", status.sinr5g)
        assertEquals("-90", status.rsrp4g)
        assertEquals("14", status.sinr4g)
        assertEquals(12.5, status.cpuUsagePercent ?: -1.0, 0.01)
        assertEquals("48", status.temperature)
        assertEquals("42%", status.memoryUsage)
    }

    @Test
    fun `fetches read-only cell lock and band lock status from cmd 160 and cmd 161`() {
        val transport = StubTelemetryTransport(
            mapOf(
                160 to """{"success":true,"PCI":"123","FREQ":"1800","PCI_5G":"456","FREQ_5G":"632000","current_band":"B3","current_band_5g":"N78","lte_lock_sw":"1","lte_lock_pci":"123","lte_lock_freq":"1800","nr_lock_sw":"0"}""",
                161 to """{"success":true,"band_4g_switch":"1","band_5g_switch":"0"}""",
            )
        )
        val telemetry = RouterTelemetryClient(ZltRouterClient(settings, transport))

        val lock = telemetry.fetchCellAndBandLock()
        assertEquals("123", lock.servingPci4g)
        assertEquals("456", lock.servingPci5g)
        assertEquals("B3", lock.currentBands4g)
        assertEquals("N78", lock.currentBand5g)
        assertTrue(lock.lteLockEnabled)
        assertFalse(lock.nrLockEnabled)
        assertTrue(lock.bandLock4gEnabled)
        assertFalse(lock.bandLock5gEnabled)
    }
}
