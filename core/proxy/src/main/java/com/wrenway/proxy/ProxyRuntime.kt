package com.wrenway.proxy

import android.os.SystemClock
import com.github.kr328.clash.core.Clash
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TrafficSample(
    val upload: Long,
    val download: Long,
)

data class ProxyTraffic(
    val uploadTotal: Long = 0,
    val downloadTotal: Long = 0,
    val uploadSpeed: Long = 0,
    val downloadSpeed: Long = 0,
    val samples: List<TrafficSample> = emptyList(),
)

object ProxyRuntime {
    private const val TRAFFIC_HISTORY = 60

    private val mutableState = MutableStateFlow<ProxyState>(ProxyState.Disconnected)
    private val mutableTraffic = MutableStateFlow(ProxyTraffic())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var trafficJob: Job? = null
    private var sessionUpload = 0L
    private var sessionDownload = 0L
    private var samples = emptyList<TrafficSample>()
    private var speedUpload = 0L
    private var speedDownload = 0L

    @Volatile
    private var preserveSession = false

    var connectedAtElapsed: Long = 0L
        private set

    val state: StateFlow<ProxyState>
        get() = mutableState.asStateFlow()

    val traffic: StateFlow<ProxyTraffic>
        get() = mutableTraffic.asStateFlow()

    internal fun update(state: ProxyState) {
        if (state == ProxyState.Disconnected || state is ProxyState.Failed) {
            preserveSession = false
        }
        if (state == ProxyState.Disconnected) {
            resetCounters()
            mutableTraffic.value = ProxyTraffic()
        }

        mutableState.value = state
        if (state == ProxyState.Connected) {
            if (!preserveSession) {
                connectedAtElapsed = SystemClock.elapsedRealtime()
            }
        } else if (state != ProxyState.Connecting && !preserveSession) {
            connectedAtElapsed = 0L
        }
    }

    /**
     * Switches the tunnel configuration (routes / DNS mode) while keeping the visible
     * session duration and traffic counters across the short service restart.
     */
    internal fun beginModeSwitch() {
        preserveSession = true
        mutableState.value = ProxyState.Connecting
    }

    internal fun startTrafficPolling() {
        val preserve = preserveSession
        preserveSession = false

        trafficJob?.cancel()
        if (!preserve) {
            resetCounters()
            mutableTraffic.value = ProxyTraffic()
        }

        runCatching { Clash.queryTrafficNow() }
        trafficJob = scope.launch { pollLoop() }
    }

    internal fun stopTrafficPolling() {
        trafficJob?.cancel()
        trafficJob = null

        if (!preserveSession) {
            resetCounters()
            mutableTraffic.value = ProxyTraffic()
        }
    }

    private suspend fun pollLoop() {
        var lastAt = SystemClock.elapsedRealtime()

        while (currentCoroutineContext().isActive) {
            val now = SystemClock.elapsedRealtime()
            val delta = runCatching { TrafficCodec.decode(Clash.queryTrafficNow()) }
                .getOrDefault(0L to 0L)
            val elapsed = (now - lastAt).coerceAtLeast(1)

            speedUpload = delta.first * 1000 / elapsed
            speedDownload = delta.second * 1000 / elapsed
            sessionUpload += delta.first
            sessionDownload += delta.second
            samples = (samples + TrafficSample(speedUpload, speedDownload))
                .takeLast(TRAFFIC_HISTORY)

            mutableTraffic.value = ProxyTraffic(
                uploadTotal = sessionUpload,
                downloadTotal = sessionDownload,
                uploadSpeed = speedUpload,
                downloadSpeed = speedDownload,
                samples = samples,
            )

            lastAt = now
            delay(1_000)
        }
    }

    private fun resetCounters() {
        sessionUpload = 0L
        sessionDownload = 0L
        samples = emptyList()
        speedUpload = 0L
        speedDownload = 0L
    }
}
