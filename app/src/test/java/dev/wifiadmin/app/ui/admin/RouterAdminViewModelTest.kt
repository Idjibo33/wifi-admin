package dev.wifiadmin.app.ui.admin

import dev.wifiadmin.app.data.AppClock
import dev.wifiadmin.app.data.RouterAdminGateway
import dev.wifiadmin.router.control.WifiBand
import dev.wifiadmin.router.control.WifiBandUpdate
import dev.wifiadmin.router.telemetry.CellAndBandLockStatus
import dev.wifiadmin.router.telemetry.CellularHardwareStatus
import dev.wifiadmin.router.telemetry.WanByteCounters
import dev.wifiadmin.router.telemetry.WanFlowStats
import dev.wifiadmin.router.telemetry.WifiRadioBandConfig
import dev.wifiadmin.router.telemetry.WifiRadiosConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RouterAdminViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `refreshAll loads phase 1 telemetry and generates local wifi qr payloads`() = runTest {
        val fakeGateway = FakeRouterAdminGateway()
        val clock = object : AppClock {
            override fun monotonicMillis() = 1_000L
            override fun wallClockMillis() = 1_000L
        }
        val vm = RouterAdminViewModel(fakeGateway, clock)

        vm.refreshAll()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals("15.5 GB", state.wanFlow?.monthlyTotalFlow)
        assertEquals("5G(NSA)", state.cellularHardware?.networkType)
        assertEquals("Maison-24", state.wifiRadios?.band24g?.ssid)
        assertEquals("WIFI:T:WPA;S:Maison-24;P:Secret24;;", state.qr24gPayload)
        assertNotNull(state.cellAndBandLock)
    }

    @Test
    fun `rebootRouter triggers gateway reboot and sets confirmation message`() = runTest {
        val fakeGateway = FakeRouterAdminGateway()
        val clock = object : AppClock {
            override fun monotonicMillis() = 1_000L
            override fun wallClockMillis() = 1_000L
        }
        val vm = RouterAdminViewModel(fakeGateway, clock)

        vm.rebootRouter()
        advanceUntilIdle()

        assertTrue(fakeGateway.rebootCalled)
        assertTrue(vm.uiState.value.statusMessage.orEmpty().contains("Redémarrage"))
    }
}

private class FakeRouterAdminGateway : RouterAdminGateway {
    var rebootCalled = false

    override suspend fun fetchWanBytes(): WanByteCounters = WanByteCounters(1_000_000L, 500_000L)
    override suspend fun fetchWanFlow(): WanFlowStats = WanFlowStats("12 GB", "3.5 GB", "15.5 GB")
    override suspend fun fetchCellularAndHardware(): CellularHardwareStatus = CellularHardwareStatus(
        networkType = "5G(NSA)",
        signalLevel = 4,
        operator = "Airtel",
        boardType = "ZLT X17M",
        iduType = "ZLT W304VA PRO",
        rsrp5g = "-82",
        sinr5g = "18",
        rsrp4g = "-90",
        sinr4g = "12",
        cpuUsagePercent = 14.0,
        temperature = "46",
        memoryUsage = "40%",
    )

    override suspend fun fetchCellAndBandLock(): CellAndBandLockStatus = CellAndBandLockStatus(
        servingPci4g = "123",
        servingFreq4g = "1800",
        servingPci5g = "456",
        servingFreq5g = "632000",
        currentBands4g = "B3",
        currentBand5g = "N78",
        lteLockEnabled = false,
        nrLockEnabled = false,
        bandLock4gEnabled = false,
        bandLock5gEnabled = false,
    )

    override suspend fun fetchWifiRadios(): WifiRadiosConfig = WifiRadiosConfig(
        band24g = WifiRadioBandConfig(true, true, "Maison-24", "Secret24", "2", "6"),
        band5g = WifiRadioBandConfig(true, true, "Maison-5G", "Secret5G", "2", "36"),
    )

    override suspend fun updateWifiBand(band: WifiBand, update: WifiBandUpdate): Boolean = true
    override suspend fun reboot(): Boolean {
        rebootCalled = true
        return true
    }

    override suspend fun startPing(target: String, pingTimes: Int) {}
    override suspend fun readPingOutput(): String = "PING OK"
    override suspend fun stopPing() {}
    override suspend fun startTraceroute(target: String) {}
    override suspend fun isTracerouteRunning(): Boolean = false
    override suspend fun readTracerouteOutput(): String = "TRACE OK"
    override suspend fun stopTraceroute() {}
}
