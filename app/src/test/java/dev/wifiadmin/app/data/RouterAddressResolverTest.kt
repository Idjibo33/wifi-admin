package dev.wifiadmin.app.data

import dev.wifiadmin.app.ui.login.FALLBACK_HOST
import dev.wifiadmin.app.ui.login.LoginViewModel
import dev.wifiadmin.router.DeviceSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RouterAddressResolverTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class MutableMonitor(initial: LocalNetworkStatus) : NetworkMonitor {
        val status = MutableStateFlow(initial)
        override fun currentStatus(): LocalNetworkStatus = status.value
        override fun observeStatus(): Flow<LocalNetworkStatus> = status
    }

    private val homeWifi = LocalNetworkStatus.LocalWifi(
        NetworkIdentity(interfaceName = "wlan0", gateway = "192.168.10.1", addressPrefix = "192.168.10.0/24")
    )

    private val otherWifi = LocalNetworkStatus.DifferentNetwork(
        NetworkIdentity(interfaceName = "wlan0", gateway = "10.0.0.1", addressPrefix = "10.0.0.0/24")
    )

    @Test
    fun `extracts gateway from LocalWifi and DifferentNetwork`() = runTest(dispatcher) {
        val monitor = MutableMonitor(homeWifi)
        val resolver = RouterAddressResolver(monitor)

        assertEquals("192.168.10.1", resolver.currentSuggestion())
        assertEquals("192.168.10.1", resolver.observeSuggestedAddress().first())

        monitor.status.value = otherWifi
        assertEquals("10.0.0.1", resolver.currentSuggestion())
        assertEquals("10.0.0.1", resolver.observeSuggestedAddress().first())
    }

    @Test
    fun `returns null when Wi-Fi is unavailable or absent`() = runTest(dispatcher) {
        val monitor = MutableMonitor(LocalNetworkStatus.NoWifi)
        val resolver = RouterAddressResolver(monitor)

        assertNull(resolver.currentSuggestion())
        assertNull(resolver.observeSuggestedAddress().first())

        monitor.status.value = LocalNetworkStatus.NotOnWifi
        assertNull(resolver.currentSuggestion())
        assertNull(resolver.observeSuggestedAddress().first())
    }

    @Test
    fun `LoginViewModel reflects detected gateway and marks fallback when Wi-Fi drops`() = runTest(dispatcher) {
        val monitor = MutableMonitor(homeWifi)
        val resolver = RouterAddressResolver(monitor)
        val adapter = object : RouterAdapter {
            override val displayName = "Fake"
            override suspend fun connect(host: String, username: String, password: String) = true
            override suspend fun fetchDevices() = DeviceSnapshot(emptyList())
            override fun disconnect() = Unit
        }

        val vm = LoginViewModel(
            repository = RouterRepository(adapter, dispatcher),
            addressResolver = resolver,
        )
        advanceUntilIdle()

        assertEquals("192.168.10.1", vm.state.value.host)
        assertTrue(vm.state.value.hostWasDetected)

        monitor.status.value = LocalNetworkStatus.NoWifi
        advanceUntilIdle()

        assertFalse(vm.state.value.hostWasDetected)
    }

    @Test
    fun `LoginViewModel keeps fallback host when no Wi-Fi is detected initially`() = runTest(dispatcher) {
        val monitor = MutableMonitor(LocalNetworkStatus.NoWifi)
        val resolver = RouterAddressResolver(monitor)
        val adapter = object : RouterAdapter {
            override val displayName = "Fake"
            override suspend fun connect(host: String, username: String, password: String) = true
            override suspend fun fetchDevices() = DeviceSnapshot(emptyList())
            override fun disconnect() = Unit
        }

        val vm = LoginViewModel(
            repository = RouterRepository(adapter, dispatcher),
            addressResolver = resolver,
        )
        advanceUntilIdle()

        assertEquals(FALLBACK_HOST, vm.state.value.host)
        assertFalse(vm.state.value.hostWasDetected)
    }
}
