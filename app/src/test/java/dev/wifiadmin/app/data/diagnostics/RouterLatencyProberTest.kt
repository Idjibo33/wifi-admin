package dev.wifiadmin.app.data.diagnostics

import dev.wifiadmin.app.data.AppClock
import dev.wifiadmin.app.data.LocalNetworkPermissionGateway
import dev.wifiadmin.app.data.LocalNetworkPermissionState
import dev.wifiadmin.app.data.LocalNetworkPermissionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket

class RouterLatencyProberTest {

    @Test
    fun `summarize computes median, min, max and jitter for odd and even samples`() {
        val odd = RouterLatencyStats.summarize(
            host = "192.168.1.1",
            samplesMillis = listOf(10L, 4L, 6L, 20L, 8L),
            totalProbes = 5,
            measuredAtMillis = 123L,
        )
        assertEquals(8L, odd.medianMillis)
        assertEquals(4L, odd.minMillis)
        assertEquals(20L, odd.maxMillis)
        assertEquals(5, odd.successfulProbes)
        // |4-10|=6, |6-4|=2, |20-6|=14, |8-20|=12 -> sum=34 / 4 = 8.5
        assertEquals(8.5, odd.jitterMillis!!, 0.001)

        val even = RouterLatencyStats.summarize(
            host = "192.168.1.1",
            samplesMillis = listOf(4L, 10L),
            totalProbes = 2,
            measuredAtMillis = 123L,
        )
        assertEquals(7L, even.medianMillis)
        assertEquals(6.0, even.jitterMillis!!, 0.001)

        val single = RouterLatencyStats.summarize(
            host = "192.168.1.1",
            samplesMillis = listOf(5L),
            totalProbes = 5,
            measuredAtMillis = 123L,
        )
        assertEquals(5L, single.medianMillis)
        assertNull(single.jitterMillis)
    }

    @Test
    fun `prober fails fast with PermissionRequired without opening a socket`() = runBlocking {
        var routeResolved = false
        val prober = TcpRouterLatencyProber(
            routeProvider = {
                routeResolved = true
                null
            },
            localNetworkPermissionGateway = FakePermissionGateway(allowed = false),
            clock = JvmTestClock(),
        )

        val outcome = prober.measure(host = "127.0.0.1", port = 80)

        assertEquals(RouterLatencyOutcome.PermissionRequired, outcome)
        assertTrue("routeProvider must not be called when permission is denied", !routeResolved)
    }

    @Test
    fun `prober fails fast with NoWifi when routeProvider returns null`() = runBlocking {
        val prober = TcpRouterLatencyProber(
            routeProvider = { null },
            localNetworkPermissionGateway = FakePermissionGateway(allowed = true),
            clock = JvmTestClock(),
        )

        val outcome = prober.measure(host = "127.0.0.1", port = 80)

        assertEquals(RouterLatencyOutcome.NoWifi, outcome)
    }

    @Test
    fun `prober measures real loopback TCP handshake RTT cleanly`() = runBlocking {
        ServerSocket(0, 50, InetAddress.getByName("127.0.0.1")).use { server ->
            val prober = TcpRouterLatencyProber(
                routeProvider = null,
                localNetworkPermissionGateway = FakePermissionGateway(allowed = true),
                clock = JvmTestClock(),
            )

            val outcome = prober.measure(host = "127.0.0.1", port = server.localPort, probeCount = 5)

            assertTrue("Expected Success but got $outcome", outcome is RouterLatencyOutcome.Success)
            val result = (outcome as RouterLatencyOutcome.Success).result
            assertEquals("127.0.0.1", result.host)
            assertEquals(5, result.successfulProbes)
            assertEquals(5, result.totalProbes)
            val median = requireNotNull(result.medianMillis)
            assertTrue(requireNotNull(result.minMillis) <= median)
            assertTrue(median <= requireNotNull(result.maxMillis))
            assertNotNull(result.jitterMillis)
        }
    }

    @Test
    fun `prober returns Unreachable on blank host`() = runBlocking {
        val prober = TcpRouterLatencyProber(clock = JvmTestClock())
        assertEquals(RouterLatencyOutcome.Unreachable, prober.measure(host = "   "))
    }

    private class JvmTestClock : AppClock {
        override fun monotonicMillis(): Long = System.nanoTime() / 1_000_000L
        override fun wallClockMillis(): Long = System.currentTimeMillis()
    }

    private class FakePermissionGateway(allowed: Boolean) : LocalNetworkPermissionGateway {
        private val _state = MutableStateFlow(
            LocalNetworkPermissionState(
                status = if (allowed) LocalNetworkPermissionStatus.Granted else LocalNetworkPermissionStatus.Required,
                canAskAgain = !allowed,
            )
        )
        override val state: StateFlow<LocalNetworkPermissionState> = _state
        override fun refreshStatus(): LocalNetworkPermissionState = _state.value
        override fun requestIfNeeded(launch: (String) -> Unit): Boolean = false
        override fun onRequestResult(granted: Boolean, rationale: Boolean) = Unit
    }
}
