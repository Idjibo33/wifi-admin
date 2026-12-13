package dev.wifiadmin.router.telemetry

/**
 * Computes live WAN download/upload throughput (Mbps) from cumulative byte
 * counters (`cmd 18`) and monotonic timestamps.
 *
 * Ignores negative deltas (router reboot or counter wrap) and resets the
 * baseline cleanly.
 */
class WanThroughputCalculator {

    private var previousCounters: WanByteCounters? = null
    private var previousElapsedMs: Long = 0L

    fun recordSample(counters: WanByteCounters, elapsedMs: Long): WanThroughput? {
        val prev = previousCounters
        val prevTime = previousElapsedMs

        previousCounters = counters
        previousElapsedMs = elapsedMs

        if (prev == null) return null

        val dtMs = elapsedMs - prevTime
        if (dtMs <= 0L) return null

        val dRx = counters.rxBytes - prev.rxBytes
        val dTx = counters.txBytes - prev.txBytes
        if (dRx < 0L || dTx < 0L) return null

        val dtSeconds = dtMs / 1000.0
        val downloadMbps = (dRx * 8.0) / (dtSeconds * 1_000_000.0)
        val uploadMbps = (dTx * 8.0) / (dtSeconds * 1_000_000.0)
        return WanThroughput(downloadMbps = downloadMbps, uploadMbps = uploadMbps)
    }

    fun reset() {
        previousCounters = null
        previousElapsedMs = 0L
    }
}
