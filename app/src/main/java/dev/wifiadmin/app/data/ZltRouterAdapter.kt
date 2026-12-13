package dev.wifiadmin.app.data

import dev.wifiadmin.router.DeviceSnapshot
import dev.wifiadmin.router.RouterAuthenticationException
import dev.wifiadmin.router.RouterCooldownException
import dev.wifiadmin.router.RouterNetworkException
import dev.wifiadmin.router.RouterProtocolException
import dev.wifiadmin.router.RouterSettings
import dev.wifiadmin.router.ZltRouterClient
import dev.wifiadmin.router.control.RouterControlClient
import dev.wifiadmin.router.control.WifiBand
import dev.wifiadmin.router.control.WifiBandUpdate
import dev.wifiadmin.router.telemetry.CellAndBandLockStatus
import dev.wifiadmin.router.telemetry.CellularHardwareStatus
import dev.wifiadmin.router.telemetry.RouterTelemetryClient
import dev.wifiadmin.router.telemetry.WanByteCounters
import dev.wifiadmin.router.telemetry.WanFlowStats
import dev.wifiadmin.router.telemetry.WifiRadiosConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.SocketTimeoutException

/**
 * The ZLT adapter.
 *
 * This is the **only** place in the app that knows the ZLT protocol lives
 * behind `router-core`. Everything else speaks in terms of
 * [RouterAdapter].
 */
class ZltRouterAdapter : RouterAdapter, RouterAdminGateway {

    override val displayName: String = "ZLT"

    private var client: ZltRouterClient? = null

    override suspend fun connect(host: String, username: String, password: String): Boolean {
        val settings = object : RouterSettings {
            override val routerHost = host
            override val username = username
            override val password = password
        }
        val newClient = ZltRouterClient(settings)
        return try {
            val accepted = newClient.login()
            if (accepted) {
                client = newClient
            } else {
                newClient.invalidateSession()
            }
            accepted
        } catch (e: RouterAuthenticationException) {
            throw RouterUnavailableException.AuthenticationFailed(e)
        } catch (e: RouterCooldownException) {
            throw RouterUnavailableException.Cooldown(e.retryAfterSeconds)
        } catch (e: RouterNetworkException) {
            throw e.toAppFailure()
        } catch (e: RouterProtocolException) {
            throw RouterUnavailableException.UnexpectedResponse(e)
        }
    }

    override suspend fun fetchDevices(): DeviceSnapshot {
        val active = client ?: throw RouterUnavailableException.NotConnected()
        return try {
            active.fetchDevices()
        } catch (e: RouterAuthenticationException) {
            // A read carries no password: this can only be a session that
            // could not be renewed. Drop it so no further read reuses it.
            disconnect()
            throw RouterUnavailableException.SessionExpired(e)
        } catch (e: RouterCooldownException) {
            throw RouterUnavailableException.Cooldown(e.retryAfterSeconds)
        } catch (e: RouterNetworkException) {
            throw e.toAppFailure()
        } catch (e: RouterProtocolException) {
            throw RouterUnavailableException.UnexpectedResponse(e)
        }
    }

    override fun disconnect() {
        // Detach first: `invalidateSession()` waits for the client's lock, and
        // a concurrent `connect()` must not have its new client cleared by the
        // tail of this call.
        val previous = client
        client = null
        previous?.invalidateSession()
    }

    // ---- RouterAdminGateway (Phase 1 telemetry + Phase 2 controlled writes) ----

    override suspend fun fetchWanBytes(): WanByteCounters? =
        runOnRouter { RouterTelemetryClient(it).fetchWanBytes() }

    override suspend fun fetchWanFlow(): WanFlowStats =
        runOnRouter { RouterTelemetryClient(it).fetchWanFlow() }

    override suspend fun fetchCellularAndHardware(): CellularHardwareStatus =
        runOnRouter { RouterTelemetryClient(it).fetchCellularAndHardware() }

    override suspend fun fetchCellAndBandLock(): CellAndBandLockStatus =
        runOnRouter { RouterTelemetryClient(it).fetchCellAndBandLock() }

    override suspend fun fetchWifiRadios(): WifiRadiosConfig =
        runOnRouter { RouterTelemetryClient(it).fetchWifiRadios() }

    override suspend fun updateWifiBand(band: WifiBand, update: WifiBandUpdate): Boolean =
        runOnRouter { RouterControlClient(it).updateWifiBand(band, update) }

    override suspend fun reboot(): Boolean =
        runOnRouter { RouterControlClient(it).reboot() }

    override suspend fun startPing(target: String, pingTimes: Int) =
        runOnRouter { RouterControlClient(it).startPing(target, pingTimes) }

    override suspend fun readPingOutput(): String =
        runOnRouter { RouterControlClient(it).readPingOutput() }

    override suspend fun stopPing() =
        runOnRouter { RouterControlClient(it).stopPing() }

    override suspend fun startTraceroute(target: String) =
        runOnRouter { RouterControlClient(it).startTraceroute(target) }

    override suspend fun isTracerouteRunning(): Boolean =
        runOnRouter { RouterControlClient(it).isTracerouteRunning() }

    override suspend fun readTracerouteOutput(): String =
        runOnRouter { RouterControlClient(it).readTracerouteOutput() }

    override suspend fun stopTraceroute() =
        runOnRouter { RouterControlClient(it).stopTraceroute() }

    private suspend fun <T> runOnRouter(block: (ZltRouterClient) -> T): T =
        withContext(Dispatchers.IO) {
            val active = client ?: throw RouterUnavailableException.NotConnected()
            try {
                block(active)
            } catch (e: RouterAuthenticationException) {
                disconnect()
                throw RouterUnavailableException.SessionExpired(e)
            } catch (e: RouterCooldownException) {
                throw RouterUnavailableException.Cooldown(e.retryAfterSeconds)
            } catch (e: RouterNetworkException) {
                throw e.toAppFailure()
            } catch (e: RouterProtocolException) {
                throw RouterUnavailableException.UnexpectedResponse(e)
            }
        }

    private fun RouterNetworkException.toAppFailure(): RouterUnavailableException {
        val timedOut = generateSequence<Throwable>(this) { it.cause }
            .any { it is SocketTimeoutException }
        return if (timedOut) {
            RouterUnavailableException.Timeout(this)
        } else {
            RouterUnavailableException.Unreachable(this)
        }
    }
}
