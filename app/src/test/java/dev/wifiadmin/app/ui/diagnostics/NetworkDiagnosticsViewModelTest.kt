package dev.wifiadmin.app.ui.diagnostics

import dev.wifiadmin.app.data.LocalNetworkStatus
import dev.wifiadmin.app.data.NetworkIdentity
import dev.wifiadmin.app.data.NetworkMonitor
import dev.wifiadmin.app.data.RouterAdapter
import dev.wifiadmin.app.data.RouterRepository
import dev.wifiadmin.app.data.diagnostics.LatencyHealth
import dev.wifiadmin.app.data.diagnostics.RouterLatencyOutcome
import dev.wifiadmin.app.data.diagnostics.RouterLatencyProbeResult
import dev.wifiadmin.app.data.diagnostics.RouterLatencyProber
import dev.wifiadmin.app.data.diagnostics.SignalHealth
import dev.wifiadmin.app.data.diagnostics.WifiLinkInfo
import dev.wifiadmin.app.data.diagnostics.WifiLinkInfoProvider
import dev.wifiadmin.router.DevicePresence
import dev.wifiadmin.router.DeviceSignal
import dev.wifiadmin.router.DeviceSnapshot
import dev.wifiadmin.router.RouterDevice
import dev.wifiadmin.router.WifiBand
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NetworkDiagnosticsViewModelTest {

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
    fun `loads link info, analyzes router snapshot and measures latency cleanly`() = runTest(testDispatcher) {
        val monitor = FakeNetworkMonitor(
            LocalNetworkStatus.LocalWifi(
                NetworkIdentity(gateway = "192.168.1.1", addressPrefix = "192.168.1", interfaceName = "wlan0")
            )
        )
        val repository = connectedRepository(monitor)
        val prober = FakeLatencyProber { host, _, _ ->
            RouterLatencyOutcome.Success(
                RouterLatencyProbeResult(
                    host = host,
                    medianMillis = 4L,
                    minMillis = 3L,
                    maxMillis = 6L,
                    jitterMillis = 1.0,
                    successfulProbes = 5,
                    totalProbes = 5,
                    measuredAtMillis = 5_000L,
                )
            )
        }
        val vm = NetworkDiagnosticsViewModel(
            repository = repository,
            monitor = monitor,
            linkProvider = object : WifiLinkInfoProvider {
                override fun current(): WifiLinkInfo = WifiLinkInfo(
                    linkSpeedMbps = 433,
                    rssiDbm = -52,
                    frequencyMhz = 5180,
                    bandLabel = "5 GHz",
                    wifiStandard = "Wi-Fi 5 (802.11ac)",
                )
            },
            latencyProber = prober,
        )
        advanceUntilIdle()

        assertTrue(vm.state.value.isNetworkOk)
        assertEquals("192.168.1.1", vm.state.value.routerHost)
        assertEquals(SignalHealth.EXCELLENT, vm.state.value.healthSummary.phoneLinkHealth)
        assertEquals(1, vm.state.value.healthSummary.weakSignalDevices.size)

        vm.measureLatency()
        advanceUntilIdle()

        assertFalse(vm.state.value.isProbingLatency)
        assertNull(vm.state.value.latencyError)
        assertEquals(4L, vm.state.value.latencyResult?.medianMillis)
        assertEquals(LatencyHealth.EXCELLENT, vm.state.value.healthSummary.latencyHealth)
    }

    @Test
    fun `cancelling active latency probe sets latencyCancelled and stops probing`() = runTest(testDispatcher) {
        val monitor = FakeNetworkMonitor(
            LocalNetworkStatus.LocalWifi(
                NetworkIdentity(gateway = "192.168.1.1", addressPrefix = "192.168.1", interfaceName = "wlan0")
            )
        )
        val repository = connectedRepository(monitor)
        val gate = CompletableDeferred<RouterLatencyOutcome>()
        val prober = FakeLatencyProber { _, _, _ -> gate.await() }

        val vm = NetworkDiagnosticsViewModel(
            repository = repository,
            monitor = monitor,
            linkProvider = null,
            latencyProber = prober,
        )
        advanceUntilIdle()

        vm.measureLatency()
        advanceUntilIdle()
        assertTrue(vm.state.value.isProbingLatency)

        vm.cancelLatencyProbe()
        advanceUntilIdle()

        assertFalse(vm.state.value.isProbingLatency)
        assertTrue(vm.state.value.latencyCancelled)
    }

    @Test
    fun `network loss during active probe cancels probe and reports NO_WIFI`() = runTest(testDispatcher) {
        val monitor = FakeNetworkMonitor(
            LocalNetworkStatus.LocalWifi(
                NetworkIdentity(gateway = "192.168.1.1", addressPrefix = "192.168.1", interfaceName = "wlan0")
            )
        )
        val repository = connectedRepository(monitor)
        val gate = CompletableDeferred<RouterLatencyOutcome>()
        val prober = FakeLatencyProber { _, _, _ -> gate.await() }

        val vm = NetworkDiagnosticsViewModel(
            repository = repository,
            monitor = monitor,
            linkProvider = null,
            latencyProber = prober,
        )
        advanceUntilIdle()

        vm.measureLatency()
        advanceUntilIdle()
        assertTrue(vm.state.value.isProbingLatency)

        monitor.emit(LocalNetworkStatus.NoWifi)
        advanceUntilIdle()

        assertFalse(vm.state.value.isNetworkOk)
        assertFalse(vm.state.value.isProbingLatency)
        assertEquals(RouterLatencyError.NO_WIFI, vm.state.value.latencyError)
    }

    @Test
    fun `permission required error is surfaced cleanly`() = runTest(testDispatcher) {
        val monitor = FakeNetworkMonitor(
            LocalNetworkStatus.LocalWifi(
                NetworkIdentity(gateway = "192.168.1.1", addressPrefix = "192.168.1", interfaceName = "wlan0")
            )
        )
        val repository = connectedRepository(monitor)
        val prober = FakeLatencyProber { _, _, _ -> RouterLatencyOutcome.PermissionRequired }

        val vm = NetworkDiagnosticsViewModel(
            repository = repository,
            monitor = monitor,
            linkProvider = null,
            latencyProber = prober,
        )
        advanceUntilIdle()

        vm.measureLatency()
        advanceUntilIdle()

        assertEquals(RouterLatencyError.PERMISSION_REQUIRED, vm.state.value.latencyError)
        assertNotNull(NetworkDiagnosticsPresentation.latencyErrorMessage(RouterLatencyError.PERMISSION_REQUIRED))
    }

    private suspend fun connectedRepository(monitor: NetworkMonitor): RouterRepository {
        val snapshot = DeviceSnapshot(
            devices = listOf(
                RouterDevice(
                    mac = "AA:BB:CC:DD:EE:11",
                    ip = "192.168.1.25",
                    name = "Camera-Jardin",
                    bands = setOf(WifiBand.BAND_2_4_GHZ),
                    signal = DeviceSignal(rssiDbm = -81, txRateMbps = "24 Mbps", rxRateMbps = "18 Mbps", ssid = "Home"),
                    interfaceName = "wl0",
                    leaseExpiry = null,
                    ipv6 = null,
                    presence = DevicePresence.ACTIVE,
                )
            )
        )
        val adapter = object : RouterAdapter {
            override val displayName: String = "ZLT Test"
            override suspend fun connect(host: String, username: String, password: String): Boolean = true
            override suspend fun fetchDevices(): DeviceSnapshot = snapshot
            override fun disconnect() = Unit
        }
        val repo = RouterRepository(
            adapter = adapter,
            ioDispatcher = testDispatcher,
            networkMonitor = monitor,
        )
        repo.connect("192.168.1.1", "admin", "secret")
        repo.refresh()
        return repo
    }

    private class FakeNetworkMonitor(initial: LocalNetworkStatus) : NetworkMonitor {
        private val flow = MutableStateFlow(initial)
        override fun currentStatus(): LocalNetworkStatus = flow.value
        override fun observeStatus(): Flow<LocalNetworkStatus> = flow
        fun emit(status: LocalNetworkStatus) {
            flow.value = status
        }
    }

    private class FakeLatencyProber(
        private val block: suspend (String, Int, Int) -> RouterLatencyOutcome
    ) : RouterLatencyProber {
        override suspend fun measure(host: String, port: Int, probeCount: Int): RouterLatencyOutcome =
            block(host, port, probeCount)
    }
}
