package dev.wifiadmin.app.data.diagnostics

import dev.wifiadmin.app.data.AppClock
import dev.wifiadmin.app.data.LocalNetworkPermissionGateway
import dev.wifiadmin.app.data.SystemAppClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import kotlin.math.abs
import kotlin.math.roundToLong

/** Result of a local latency probe sequence to the LAN router. */
data class RouterLatencyProbeResult(
    val host: String,
    val medianMillis: Long?,
    val minMillis: Long?,
    val maxMillis: Long?,
    val jitterMillis: Double?,
    val successfulProbes: Int,
    val totalProbes: Int,
    val measuredAtMillis: Long,
)

/** Outcome of a local router latency measurement. */
sealed class RouterLatencyOutcome {
    data class Success(val result: RouterLatencyProbeResult) : RouterLatencyOutcome()
    data object NoWifi : RouterLatencyOutcome()
    data object PermissionRequired : RouterLatencyOutcome()
    data object Unreachable : RouterLatencyOutcome()
    data object Timeout : RouterLatencyOutcome()
    data object Cancelled : RouterLatencyOutcome()
}

/** Measures local LAN round-trip time to the router without contacting any external server. */
interface RouterLatencyProber {
    suspend fun measure(
        host: String,
        port: Int = DEFAULT_ROUTER_PORT,
        probeCount: Int = DEFAULT_PROBE_COUNT,
    ): RouterLatencyOutcome

    companion object {
        const val DEFAULT_ROUTER_PORT: Int = 80
        const val DEFAULT_PROBE_COUNT: Int = 5
    }
}

/**
 * Pure JVM helper for computing median, min, max, and RFC-style mean jitter
 * from a list of positive RTT samples in milliseconds.
 */
object RouterLatencyStats {
    fun summarize(
        host: String,
        samplesMillis: List<Long>,
        totalProbes: Int,
        measuredAtMillis: Long,
    ): RouterLatencyProbeResult {
        if (samplesMillis.isEmpty()) {
            return RouterLatencyProbeResult(
                host = host,
                medianMillis = null,
                minMillis = null,
                maxMillis = null,
                jitterMillis = null,
                successfulProbes = 0,
                totalProbes = totalProbes,
                measuredAtMillis = measuredAtMillis,
            )
        }
        val sorted = samplesMillis.sorted()
        val mid = sorted.size / 2
        val median = if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            ((sorted[mid - 1] + sorted[mid]) / 2.0).roundToLong()
        }
        val jitter = if (samplesMillis.size >= 2) {
            var sumDiff = 0L
            for (i in 1 until samplesMillis.size) {
                sumDiff += abs(samplesMillis[i] - samplesMillis[i - 1])
            }
            sumDiff.toDouble() / (samplesMillis.size - 1)
        } else {
            null
        }
        return RouterLatencyProbeResult(
            host = host,
            medianMillis = median,
            minMillis = sorted.first(),
            maxMillis = sorted.last(),
            jitterMillis = jitter,
            successfulProbes = samplesMillis.size,
            totalProbes = totalProbes,
            measuredAtMillis = measuredAtMillis,
        )
    }
}

/**
 * Measures TCP handshake RTT to the local router gateway.
 *
 * Security & privacy invariants:
 * - Never sends credentials or HTTP write commands.
 * - Never contacts any external host; binds sockets to the active Wi-Fi
 *   network via [routeProvider] so traffic never falls back to cellular data.
 * - Enforces Android 17+ `ACCESS_LOCAL_NETWORK` via [localNetworkPermissionGateway]
 *   before opening any socket.
 */
class TcpRouterLatencyProber(
    private val routeProvider: WifiNetworkRouteProvider? = null,
    private val localNetworkPermissionGateway: LocalNetworkPermissionGateway? = null,
    private val clock: AppClock = SystemAppClock(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val perProbeTimeoutMillis: Int = 1_500,
    private val totalBudgetMillis: Long = 8_000L,
) : RouterLatencyProber {

    override suspend fun measure(
        host: String,
        port: Int,
        probeCount: Int,
    ): RouterLatencyOutcome = withContext(ioDispatcher) {
        val cleanHost = host.trim()
        if (cleanHost.isEmpty() || probeCount <= 0) {
            return@withContext RouterLatencyOutcome.Unreachable
        }

        if (localNetworkPermissionGateway != null && localNetworkPermissionGateway.refreshStatus().blocksLocalNetwork) {
            return@withContext RouterLatencyOutcome.PermissionRequired
        }

        val route = if (routeProvider != null) {
            routeProvider.resolveForRun() ?: return@withContext RouterLatencyOutcome.NoWifi
        } else {
            null
        }

        val samples = mutableListOf<Long>()
        val startedMono = clock.monotonicMillis()
        var timedOutCount = 0

        try {
            val address: InetAddress = if (route != null) {
                route.dns.lookup(cleanHost).firstOrNull()
                    ?: return@withContext RouterLatencyOutcome.Unreachable
            } else {
                InetAddress.getByName(cleanHost)
            }

            for (attempt in 0 until probeCount) {
                ensureActive()
                val elapsed = clock.monotonicMillis() - startedMono
                if (elapsed >= totalBudgetMillis) break

                val remaining = (totalBudgetMillis - elapsed).coerceAtMost(perProbeTimeoutMillis.toLong()).toInt()
                if (remaining <= 0) break

                val socket: Socket = route?.socketFactory?.createSocket() ?: Socket()
                try {
                    val t0 = System.nanoTime()
                    socket.connect(InetSocketAddress(address, port), remaining)
                    val rttMs = ((System.nanoTime() - t0) / 1_000_000.0).roundToLong().coerceAtLeast(1L)
                    samples.add(rttMs)
                } catch (_: SocketTimeoutException) {
                    timedOutCount++
                } catch (_: IOException) {
                    // Unreachable on this probe; continue remaining probes if budget allows.
                } finally {
                    runCatching { socket.close() }
                }
            }
        } catch (_: CancellationException) {
            return@withContext RouterLatencyOutcome.Cancelled
        } catch (_: IOException) {
            return@withContext RouterLatencyOutcome.Unreachable
        }

        if (samples.isEmpty()) {
            return@withContext if (timedOutCount > 0) {
                RouterLatencyOutcome.Timeout
            } else {
                RouterLatencyOutcome.Unreachable
            }
        }

        RouterLatencyOutcome.Success(
            RouterLatencyStats.summarize(
                host = cleanHost,
                samplesMillis = samples,
                totalProbes = probeCount,
                measuredAtMillis = clock.wallClockMillis(),
            )
        )
    }
}
