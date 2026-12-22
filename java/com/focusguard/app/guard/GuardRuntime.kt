package com.focusguard.app.guard

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** In-process truth about whether [GuardService] is really running (the service lives in this process). */
object GuardRuntime {
    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val stats = LatencyStats()
    private val _latency = MutableStateFlow<LatencyStats.Snapshot?>(null)

    /** Measured detection latency on this device (null until a guarded app has been opened). */
    val latency: StateFlow<LatencyStats.Snapshot?> = _latency.asStateFlow()

    internal fun setRunning(value: Boolean) {
        _running.value = value
    }

    /** Called on the main thread by the service. */
    internal fun recordLatency(ms: Long) {
        stats.record(ms)
        _latency.value = stats.snapshot()
    }
}

enum class GuardStatus { ACTIVE, DISABLED, SERVICE_STOPPED, PERMISSION_MISSING }

fun computeGuardStatus(enabled: Boolean, running: Boolean, coreGranted: Boolean): GuardStatus = when {
    !enabled -> GuardStatus.DISABLED
    !coreGranted -> GuardStatus.PERMISSION_MISSING
    !running -> GuardStatus.SERVICE_STOPPED
    else -> GuardStatus.ACTIVE
}
