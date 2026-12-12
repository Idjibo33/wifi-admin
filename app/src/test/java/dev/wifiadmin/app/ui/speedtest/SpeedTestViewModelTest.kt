package dev.wifiadmin.app.ui.speedtest

import dev.wifiadmin.app.data.LocalNetworkStatus
import dev.wifiadmin.app.data.NetworkIdentity
import dev.wifiadmin.app.data.NetworkMonitor
import dev.wifiadmin.app.data.speedtest.FakeSpeedTestEngine
import dev.wifiadmin.app.data.speedtest.PhaseEndReason
import dev.wifiadmin.app.data.speedtest.SpeedTestHistoryCodec
import dev.wifiadmin.app.data.speedtest.SpeedTestPolicy
import dev.wifiadmin.app.data.speedtest.SpeedTestPreferencesStorage
import dev.wifiadmin.app.data.speedtest.SpeedTestRepository
import dev.wifiadmin.app.data.speedtest.SpeedTestResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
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
class SpeedTestViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakePreferences(
        initialConsent: Boolean = false,
        initialHistory: List<SpeedTestResult> = emptyList(),
        private val saveGate: CompletableDeferred<Unit>? = null,
    ) : SpeedTestPreferencesStorage {
        private val _consent = MutableStateFlow(initialConsent)
        private val _history = MutableStateFlow(initialHistory)
        val savedResults = mutableListOf<SpeedTestResult>()

        override val hasConsented: Flow<Boolean> = _consent.asStateFlow()
        override val history: Flow<List<SpeedTestResult>> = _history.asStateFlow()
        val historySnapshot: List<SpeedTestResult> get() = _history.value

        override suspend fun setConsent(agreed: Boolean) {
            _consent.value = agreed
        }

        override suspend fun saveResult(result: SpeedTestResult) {
            saveGate?.await()
            savedResults += result
            val already = _history.value.any {
                it.capturedAtWallMillis == result.capturedAtWallMillis &&
                    it.downloadBytes == result.downloadBytes &&
                    it.uploadBytes == result.uploadBytes
            }
            if (!already) {
                _history.value = (listOf(result) + _history.value)
                    .take(SpeedTestHistoryCodec.MAX_ENTRIES)
            }
        }

        override suspend fun clearHistory() {
            _history.value = emptyList()
        }
    }

    private class WifiMonitor : NetworkMonitor {
        private val wifi = LocalNetworkStatus.LocalWifi(
            NetworkIdentity(
                interfaceName = "wlan0",
                gateway = "192.168.1.1",
                addressPrefix = "192.168.1.0/24",
            )
        )
        private val flow = MutableStateFlow<LocalNetworkStatus>(wifi)
        fun setStatus(status: LocalNetworkStatus) { flow.value = status }
        override fun currentStatus(): LocalNetworkStatus = flow.value
        override fun observeStatus(): Flow<LocalNetworkStatus> = flow
    }

    private fun sampleResult(atMillis: Long = 1_700_000_000_000L) = SpeedTestResult(
        downloadMbps = 27.3,
        uploadMbps = 20.9,
        latencyMillis = 12L,
        downloadBytes = 20L * 1024 * 1024,
        uploadBytes = 10L * 1024 * 1024,
        durationMillis = 10_159L,
        capped = true,
        cappedDownload = true,
        cappedUpload = true,
        downloadDurationMillis = 6_155L,
        uploadDurationMillis = 4_004L,
        downloadEndReason = PhaseEndReason.VOLUME_CAP,
        uploadEndReason = PhaseEndReason.VOLUME_CAP,
        providerLabel = "LibreSpeed — vers local.test",
        networkKey = "192.168.1.1|192.168.1.42|24",
        wifiLink = null,
        capturedAtWallMillis = atMillis,
        jitterMillis = 1.5,
    )

    @Test
    fun `loads previous result from stored history on startup`() = runTest(dispatcher) {
        val stored = sampleResult()
        val prefs = FakePreferences(initialConsent = true, initialHistory = listOf(stored))
        val monitor = WifiMonitor()
        val repo = SpeedTestRepository(
            engine = FakeSpeedTestEngine(chunkDelayMillis = 0L),
            monitor = monitor,
            scope = this,
            ioDispatcher = dispatcher,
            policy = SpeedTestPolicy(),
        )

        val vm = SpeedTestViewModel(
            repository = repo,
            preferences = prefs,
            monitor = monitor,
            initiallyDisabled = false,
        )
        advanceUntilIdle()

        assertEquals(stored, vm.state.value.previousResult)
        assertNull(vm.state.value.result)
    }

    @Test
    fun `persists finished speed test result into preferences store`() = runTest(dispatcher) {
        val prefs = FakePreferences(initialConsent = true)
        val monitor = WifiMonitor()
        val repo = SpeedTestRepository(
            engine = FakeSpeedTestEngine(chunkDelayMillis = 0L),
            monitor = monitor,
            scope = this,
            ioDispatcher = dispatcher,
            policy = SpeedTestPolicy(),
        )

        val vm = SpeedTestViewModel(
            repository = repo,
            preferences = prefs,
            monitor = monitor,
            initiallyDisabled = false,
        )
        advanceUntilIdle()

        vm.start()
        advanceUntilIdle()

        assertNotNull(vm.state.value.result)
        assertEquals(1, prefs.savedResults.size)
        assertEquals(vm.state.value.result, prefs.savedResults.single())
        assertEquals(vm.state.value.result, vm.state.value.previousResult)
    }

    @Test
    fun `recreating viewmodel on a finished repository does not duplicate history`() = runTest(dispatcher) {
        val prefs = FakePreferences(initialConsent = true)
        val monitor = WifiMonitor()
        val repo = SpeedTestRepository(
            engine = FakeSpeedTestEngine(chunkDelayMillis = 0L),
            monitor = monitor,
            scope = this,
            ioDispatcher = dispatcher,
            policy = SpeedTestPolicy(),
        )

        val vm1 = SpeedTestViewModel(
            repository = repo,
            preferences = prefs,
            monitor = monitor,
            initiallyDisabled = false,
        )
        advanceUntilIdle()
        vm1.start()
        advanceUntilIdle()

        val vm2 = SpeedTestViewModel(
            repository = repo,
            preferences = prefs,
            monitor = monitor,
            initiallyDisabled = false,
        )
        advanceUntilIdle()

        assertNotNull(vm2.state.value.result)
        // History store deduplicates identical replayed Done emissions.
        assertEquals(1, prefs.historySnapshot.size)
    }

    @Test
    fun `requires consent before starting first speed test`() = runTest(dispatcher) {
        val prefs = FakePreferences(initialConsent = false)
        val monitor = WifiMonitor()
        val engine = FakeSpeedTestEngine(chunkDelayMillis = 0L)
        val repo = SpeedTestRepository(
            engine = engine,
            monitor = monitor,
            scope = this,
            ioDispatcher = dispatcher,
            policy = SpeedTestPolicy(),
        )

        val vm = SpeedTestViewModel(
            repository = repo,
            preferences = prefs,
            monitor = monitor,
            initiallyDisabled = false,
        )
        advanceUntilIdle()

        vm.start()
        advanceUntilIdle()

        assertTrue(vm.state.value.showConsent)
        assertEquals(0L, engine.runCountSnapshot())

        vm.dismissConsent()
        assertFalse(vm.state.value.showConsent)

        vm.start()
        vm.acceptConsentAndStart()
        advanceUntilIdle()

        assertFalse(vm.state.value.showConsent)
        assertTrue(vm.state.value.hasConsented)
        assertEquals(1L, engine.runCountSnapshot())
        assertEquals(1, prefs.savedResults.size)
    }

    @Test
    fun `history codec round-trip preserves end reasons, caps and jitter`() {
        val now = 1_700_000_000_000L
        val original = sampleResult(atMillis = now - 60_000L)
        val encoded = SpeedTestHistoryCodec.encode(listOf(original))
        val decoded = SpeedTestHistoryCodec.decode(encoded, nowMillis = now)

        assertEquals(1, decoded.size)
        val entry = decoded.single()
        assertEquals(PhaseEndReason.VOLUME_CAP, entry.downloadEndReason)
        assertEquals(PhaseEndReason.VOLUME_CAP, entry.uploadEndReason)
        assertTrue(entry.cappedDownload)
        assertTrue(entry.cappedUpload)
        assertEquals(1.5, entry.jitterMillis!!, 0.001)
        assertEquals(6_155L, entry.downloadDurationMillis)
        assertEquals(4_004L, entry.uploadDurationMillis)
    }

    @Test
    fun `concurrent network loss while persisting result is not clobbered`() = runTest(dispatcher) {
        val gate = CompletableDeferred<Unit>()
        val prefs = FakePreferences(initialConsent = true, saveGate = gate)
        val monitor = WifiMonitor()
        val repo = SpeedTestRepository(
            engine = FakeSpeedTestEngine(chunkDelayMillis = 0L),
            monitor = monitor,
            scope = this,
            ioDispatcher = dispatcher,
            policy = SpeedTestPolicy(),
        )

        val vm = SpeedTestViewModel(
            repository = repo,
            preferences = prefs,
            monitor = monitor,
            initiallyDisabled = false,
        )
        advanceUntilIdle()

        vm.start()
        advanceUntilIdle()

        // Result is already visible on screen even while persistence is suspended.
        assertNotNull(vm.state.value.result)
        assertTrue(vm.state.value.isNetworkOk)

        // Wi-Fi drops while saveResult() is suspended.
        monitor.setStatus(LocalNetworkStatus.NoWifi)
        advanceUntilIdle()
        assertFalse(vm.state.value.isNetworkOk)

        // Completing persistence must NOT overwrite isNetworkOk back to true.
        gate.complete(Unit)
        advanceUntilIdle()

        assertFalse(vm.state.value.isNetworkOk)
        assertNotNull(vm.state.value.result)
        assertEquals(1, prefs.savedResults.size)
    }
}
