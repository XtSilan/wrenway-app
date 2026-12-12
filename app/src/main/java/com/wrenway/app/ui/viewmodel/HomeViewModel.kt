package com.wrenway.app.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.wrenway.app.R
import com.wrenway.app.wrenwayApp
import com.wrenway.app.ui.screen.home.HomeNotice
import com.wrenway.app.ui.screen.home.HomeUiState
import com.wrenway.app.ui.screen.home.SystemInfo
import com.wrenway.core.data.ConnectionProbe
import com.wrenway.core.data.IpInfoRepository
import com.wrenway.core.data.WrenwayGraph
import com.wrenway.core.designsystem.util.getAppVersion
import com.wrenway.core.designsystem.util.resolveDeviceName
import com.wrenway.core.model.Device
import com.wrenway.core.model.DeviceStatus
import com.wrenway.core.model.TransportLease
import com.wrenway.core.network.SubscriptionProfile
import com.wrenway.feature.devices.DeviceOrderStore
import com.wrenway.proxy.ProxyController
import com.wrenway.proxy.ProxyMode
import com.wrenway.proxy.ProxyRuntime
import com.wrenway.proxy.ProxySettings
import com.wrenway.proxy.ProxyState
import com.wrenway.proxy.TransportPreference
import java.util.concurrent.atomic.AtomicLong

class HomeViewModel : ViewModel() {

    private val updateRepository = WrenwayGraph.container.updateRepository
    private val repository = WrenwayGraph.container.repository
    private val proxySettings = ProxySettings(wrenwayApp)
    private val leaseClientId = proxySettings.clientId
    private val orderStore = DeviceOrderStore(WrenwayGraph.container.appContext)
    private val ipInfoRepository = IpInfoRepository()

    private val _uiState = MutableStateFlow(buildState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var refreshJob: Job? = null
    private var devicesJob: Job? = null
    private var ipInfoJob: Job? = null
    private val noticeIds = AtomicLong()
    private var lastFailure: String? = null

    private val connectionProbe = ConnectionProbe()
    private var leaseRenewalJob: Job? = null
    private var versionCheckJob: Job? = null
    private var lastVersionCheckAt = 0L
    private var lastVersionReconnectAt = 0L
    private var effectiveTransport = ""
    private var activeLeaseId: String? = null
    private var leaseRequestTransport = ""
    private var leaseDeviceId = ""
    private var fallbackInProgress = false

    init {
        viewModelScope.launch {
            updateRepository.state.collect { update ->
                _uiState.update { it.copy(updateState = update) }
            }
        }
        viewModelScope.launch {
            ProxyRuntime.traffic.collect { traffic ->
                _uiState.update { it.copy(traffic = traffic) }
            }
        }
        viewModelScope.launch {
            ProxyRuntime.state.collectLatest { proxy ->
                _uiState.update { it.copy(proxyState = proxy) }
                if (proxy is ProxyState.Failed) {
                    if (proxy.message != lastFailure) {
                        lastFailure = proxy.message
                        showNotice(wrenwayApp.getString(R.string.home_notice_proxy_failed, proxy.message))
                    }
                    // A fixed transport that fails to start must free its
                    // temporary relay immediately; the TTL is only a fallback.
                    if (!fallbackInProgress && activeLeaseId != null) {
                        val deviceId = leaseDeviceId
                        viewModelScope.launch { releaseLease(deviceId) }
                    }
                } else {
                    lastFailure = null
                }

                when (proxy) {
                    ProxyState.Connected -> {
                        refreshIpInfo()
                        // Keep the tunnel's relay entry fresh while it stays
                        // connected: renew the lease, or poll the version when
                        // there is no temporary lease to renew.
                        startLeaseRenewal()
                        while (isActive) {
                            val elapsed =
                                (SystemClock.elapsedRealtime() - ProxyRuntime.connectedAtElapsed) / 1000
                            val transport = if (effectiveTransport.isNotBlank()) {
                                effectiveTransport
                            } else {
                                withContext(Dispatchers.IO) {
                                    ProxyController.currentTransportLabel()
                                }.orEmpty()
                            }
                            _uiState.update {
                                it.copy(
                                    connectedSeconds = elapsed.coerceAtLeast(0),
                                    activeTransport = transport,
                                )
                            }
                            delay(1_000)
                        }
                    }

                    ProxyState.Disconnected -> {
                        _uiState.update { it.copy(connectedSeconds = 0, activeTransport = "") }
                        refreshIpInfo()
                    }

                    else -> _uiState.update { it.copy(connectedSeconds = 0, activeTransport = "") }
                }
            }
        }
        loadDevices(force = false)
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val appVersion = withContext(Dispatchers.IO) { getAppVersion(wrenwayApp) }
            val checkUpdate = wrenwayApp.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getBoolean("check_update", true)
            _uiState.update {
                it.copy(
                    checkUpdateEnabled = checkUpdate,
                    currentAppVersionCode = appVersion.versionCode,
                    systemInfo = SystemInfo(
                        appVersion = "${appVersion.versionName} (${appVersion.versionCode})",
                        deviceModel = resolveDeviceName(),
                        androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    ),
                )
            }
            // 自动检查只在进程启动与开关打开时触发，避免首页刷新重复请求 GitHub。
            loadDevices(force = false)
            refreshIpInfo()
        }
    }

    private fun refreshIpInfo() {
        ipInfoJob?.cancel()
        ipInfoJob = viewModelScope.launch {
            _uiState.update { it.copy(ipInfoLoading = true) }
            val proxyPort = if (ProxyRuntime.state.value == ProxyState.Connected) {
                proxySettings.mixedPort.takeIf { it > 0 }
            } else {
                null
            }
            val info = runCatching { ipInfoRepository.fetch(proxyPort) }.getOrNull()
            _uiState.update { state ->
                state.copy(
                    ipInfo = info ?: state.ipInfo,
                    ipInfoLoading = false,
                )
            }
        }
    }

    /**
     * Called when the app returns to the foreground. A connected tunnel keeps
     * running across backgrounding, but its profile may point at a relay the
     * control plane has already replaced; the version check reloads it.
     */
    fun onAppForeground() {
        if (ProxyRuntime.state.value != ProxyState.Connected) return
        if (versionCheckJob?.isActive == true) return
        versionCheckJob = viewModelScope.launch { checkSubscriptionVersion() }
    }

    private suspend fun checkSubscriptionVersion() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastVersionCheckAt < VERSION_CHECK_INTERVAL_MS) return
        lastVersionCheckAt = now
        val deviceId = _uiState.value.selectedDeviceId ?: return
        val devices = runCatching { repository.refreshDevices() }.getOrNull() ?: return
        val device = devices.firstOrNull { it.id == deviceId } ?: return
        if (device.subscriptionVersion.isBlank()) return
        if (device.subscriptionVersion == proxySettings.subscriptionVersion(deviceId)) return
        reconnectWithLatestProfile(device)
    }

    /**
     * Re-downloads the profile with the current lease and lets the VPN service
     * restart onto the new relay. A cooldown prevents reconnect storms when the
     * server reports a change while a restart is already in flight.
     */
    private suspend fun reconnectWithLatestProfile(device: Device) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastVersionReconnectAt < VERSION_RECONNECT_COOLDOWN_MS) return
        if (device.subscriptionUrl.isBlank()) return
        lastVersionReconnectAt = now
        try {
            val preference = proxySettings.transportPreference
            val lease = repository.prepareTransport(
                device.id,
                transportApiValue(preference),
                leaseClientId,
            )
            if (!lease.legacy) {
                applyLease(device, lease, preference)
            }
            val profile = fetchProfile(device) ?: return
            ProxyController.connect(
                wrenwayApp,
                profile.yaml,
                _uiState.value.proxyMode,
                device.id,
                profile.subscriptionVersion,
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // The user did not ask for this reconnect, so a stale entry that
            // still works must not turn into a blocking error dialog.
            Log.w("HomeViewModel", "refresh subscription after relay change failed", error)
        }
    }

    fun selectDevice(device: Device) {
        val state = _uiState.value
        if (state.selectedDeviceId == device.id) return
        if (state.connected || state.connecting) {
            switchDevice(device)
            return
        }
        proxySettings.deviceId = device.id
        _uiState.update { it.copy(selectedDeviceId = device.id) }
    }

    private fun switchDevice(device: Device) {
        viewModelScope.launch {
            val previousId = _uiState.value.selectedDeviceId
            _uiState.update { it.copy(actionLoading = true) }
            try {
                ProxyController.stop(wrenwayApp)
                waitDisconnected()
                releaseLease(previousId)
                proxySettings.deviceId = device.id
                _uiState.update { it.copy(selectedDeviceId = device.id) }
                connectWithPreference(device, _uiState.value.proxyMode)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                showNotice(
                    wrenwayApp.getString(
                        R.string.home_notice_connect_failed,
                        error.message ?: "unknown",
                    ),
                )
            } finally {
                _uiState.update { it.copy(actionLoading = false) }
            }
        }
    }

    fun onCapsuleClick(requestPermission: (Intent) -> Unit) {
        val state = _uiState.value
        if (state.connected || state.connecting) {
            val deviceId = state.selectedDeviceId
            ProxyController.stop(wrenwayApp)
            // Release in the background; the TTL is the fallback if the app or
            // network dies before the request completes.
            viewModelScope.launch { releaseLease(deviceId) }
            return
        }

        val device = state.selectedDevice
        if (device == null) {
            showNotice(wrenwayApp.getString(R.string.home_notice_select_device))
            return
        }
        if (device.status == DeviceStatus.OFFLINE) {
            showNotice(wrenwayApp.getString(R.string.home_notice_device_offline))
            return
        }
        if (device.status == DeviceStatus.ERROR || device.status == DeviceStatus.CONNECTING) {
            showNotice(
                device.errorMessage?.takeIf { it.isNotBlank() }
                    ?: wrenwayApp.getString(R.string.home_notice_device_not_ready),
            )
            return
        }
        if (device.subscriptionUrl.isBlank()) {
            showNotice(
                device.errorMessage?.takeIf { it.isNotBlank() }
                    ?: wrenwayApp.getString(R.string.home_notice_profile_unavailable),
            )
            return
        }

        val intent = ProxyController.prepare(wrenwayApp)
        if (intent != null) {
            requestPermission(intent)
            return
        }
        connectNow()
    }

    fun connectNow() {
        val state = _uiState.value
        if (state.actionLoading || state.connected || state.proxyState == ProxyState.Connecting) {
            return
        }
        val device = state.selectedDevice ?: return

        viewModelScope.launch {
            _uiState.update { it.copy(actionLoading = true) }
            try {
                connectWithPreference(device, state.proxyMode)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                showNotice(
                    wrenwayApp.getString(
                        R.string.home_notice_connect_failed,
                        error.message ?: "unknown",
                    ),
                )
            } finally {
                _uiState.update { it.copy(actionLoading = false) }
            }
        }
    }

    private suspend fun connectWithPreference(device: Device, mode: ProxyMode) {
        val preference = proxySettings.transportPreference
        val lease = repository.prepareTransport(device.id, transportApiValue(preference), leaseClientId)
        if (lease.legacy) {
            // Legacy dual-transport Agents keep both nodes and the fallback
            // group; the Mihomo selector still chooses the transport. There is
            // no lease to renew, but the connected watchdog still tracks the
            // subscription version for this device.
            cancelLeaseRenewal()
            effectiveTransport = ""
            activeLeaseId = null
            leaseRequestTransport = ""
            leaseDeviceId = device.id
            connectProfile(device, mode)
            return
        }
        applyLease(device, lease, preference)
        val profile = fetchProfile(device) ?: return
        ProxyController.connect(
            wrenwayApp,
            profile.yaml,
            mode,
            device.id,
            profile.subscriptionVersion,
        )
        if (preference == TransportPreference.AUTO && lease.effectiveTransport == "hysteria2") {
            verifyHysteria2AndFallback(device, mode)
        } else if (preference != TransportPreference.AUTO && lease.leaseId != null) {
            // A fixed choice never auto-switches. Only a temporary relay needs
            // to be released if the service failed to start.
            if (!awaitConnected(20_000) && ProxyRuntime.state.value is ProxyState.Failed) {
                releaseLease(device.id)
            }
        }
    }

    private suspend fun connectProfile(device: Device, mode: ProxyMode) {
        val profile = fetchProfile(device) ?: return
        ProxyController.connect(
            wrenwayApp,
            profile.yaml,
            mode,
            device.id,
            profile.subscriptionVersion,
        )
    }

    private suspend fun fetchProfile(device: Device): SubscriptionProfile? {
        val profile = repository.fetchDeviceProfile(device, leaseClientId)
        if (!profile.yaml.contains("proxies:")) {
            showNotice(wrenwayApp.getString(R.string.home_notice_profile_invalid))
            return null
        }
        return profile
    }

    private fun applyLease(
        device: Device,
        lease: TransportLease,
        preference: TransportPreference,
    ) {
        effectiveTransport = transportDisplayName(lease.effectiveTransport)
        activeLeaseId = lease.leaseId
        leaseRequestTransport = transportApiValue(preference)
        leaseDeviceId = device.id
        if (lease.leaseId != null) {
            startLeaseRenewal()
        } else {
            cancelLeaseRenewal()
        }
    }

    private suspend fun verifyHysteria2AndFallback(device: Device, mode: ProxyMode) {
        // LAN mode only routes private ranges, so a public 204 probe cannot
        // verify the tunnel. Keep the user's choice instead of false-switching.
        if (proxySettings.mode == ProxyMode.LAN) return
        val connected = awaitConnected(15_000)
        var healthy = false
        if (connected) {
            // The app is excluded from its own VPN, so the probe must go
            // through the Mihomo mixed listener configured by ProxyOverrides.
            val port = proxySettings.mixedPort.takeIf { it > 0 } ?: return
            healthy = connectionProbe.check(port)
            if (!healthy) {
                delay(800)
                healthy = connectionProbe.check(port)
            }
        }
        if (healthy || fallbackInProgress) return
        // The user disconnected while the probe was running.
        if (ProxyRuntime.state.value is ProxyState.Disconnected) return

        fallbackInProgress = true
        try {
            showNotice(wrenwayApp.getString(R.string.home_notice_hy2_fallback))
            ProxyController.stop(wrenwayApp)
            waitDisconnected()
            releaseLease(device.id)
            val fallback = repository.prepareTransport(device.id, "vless", leaseClientId)
            if (fallback.legacy || fallback.effectiveTransport != "vless") {
                showNotice(
                    wrenwayApp.getString(
                        R.string.home_notice_connect_failed,
                        "VLESS unavailable",
                    ),
                )
                return
            }
            effectiveTransport = transportDisplayName(fallback.effectiveTransport)
            activeLeaseId = fallback.leaseId
            leaseRequestTransport = "vless"
            leaseDeviceId = device.id
            if (fallback.leaseId != null) {
                startLeaseRenewal()
            } else {
                cancelLeaseRenewal()
            }
            val profile = fetchProfile(device) ?: return
            ProxyController.connect(
                wrenwayApp,
                profile.yaml,
                mode,
                device.id,
                profile.subscriptionVersion,
            )
        } finally {
            fallbackInProgress = false
        }
    }

    private suspend fun awaitConnected(timeoutMs: Long): Boolean {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        var seenActive = false
        while (SystemClock.elapsedRealtime() < deadline) {
            when (val current = ProxyRuntime.state.value) {
                ProxyState.Connected -> return true
                is ProxyState.Failed -> return false
                ProxyState.Connecting -> seenActive = true
                ProxyState.Disconnected -> if (seenActive) return false
            }
            delay(200)
        }
        return false
    }

    private suspend fun waitDisconnected() {
        withTimeoutOrNull(5_000) {
            ProxyRuntime.state.first { it is ProxyState.Disconnected }
        }
    }

    private fun startLeaseRenewal() {
        leaseRenewalJob?.cancel()
        val deviceId = leaseDeviceId
        if (deviceId.isBlank()) return
        leaseRenewalJob = viewModelScope.launch {
            while (isActive) {
                delay(4 * 60 * 1000L)
                if (ProxyRuntime.state.value != ProxyState.Connected ||
                    _uiState.value.selectedDeviceId != deviceId
                ) {
                    return@launch
                }
                val transport = leaseRequestTransport
                if (activeLeaseId == null || transport.isBlank()) {
                    // The main transport has no lease response to carry the
                    // version, so poll the device list instead.
                    checkSubscriptionVersion()
                    continue
                }
                val renewed = runCatching {
                    repository.prepareTransport(deviceId, transport, leaseClientId)
                }.getOrNull() ?: continue
                activeLeaseId = renewed.leaseId
                if (renewed.subscriptionVersion.isNotBlank() &&
                    renewed.subscriptionVersion != proxySettings.subscriptionVersion(deviceId)
                ) {
                    val device = repository.devicesCache.firstOrNull { it.id == deviceId }
                    if (device != null) {
                        // The reconnect restarts this renewal job, so it must not
                        // run inside it or it would cancel itself mid-request.
                        viewModelScope.launch { reconnectWithLatestProfile(device) }
                        return@launch
                    }
                }
            }
        }
    }

    private fun cancelLeaseRenewal() {
        leaseRenewalJob?.cancel()
        leaseRenewalJob = null
    }

    private suspend fun releaseLease(deviceId: String?) {
        cancelLeaseRenewal()
        activeLeaseId = null
        leaseRequestTransport = ""
        leaseDeviceId = ""
        effectiveTransport = ""
        if (deviceId.isNullOrBlank()) return
        runCatching { repository.releaseTransportLease(deviceId, leaseClientId) }
    }

    private fun transportApiValue(preference: TransportPreference): String = when (preference) {
        TransportPreference.AUTO -> "auto"
        TransportPreference.HYSTERIA2 -> "hysteria2"
        TransportPreference.VLESS -> "vless"
    }

    private fun transportDisplayName(transport: String): String = when (transport) {
        "hysteria2" -> "HY2"
        "vless" -> "VLESS"
        else -> ""
    }

    fun notifyVpnDenied() {
        showNotice(wrenwayApp.getString(R.string.home_notice_vpn_denied))
    }

    fun switchMode(mode: ProxyMode) {
        if (_uiState.value.proxyMode == mode) return
        _uiState.update { it.copy(proxyMode = mode) }
        viewModelScope.launch {
            val applied = ProxyController.applyMode(wrenwayApp, mode)
            if (!applied) {
                showNotice(wrenwayApp.getString(R.string.home_notice_mode_failed))
            }
        }
    }

    fun startUpdate() {
        updateRepository.startUpdate()
    }

    fun checkUpdateNow() {
        viewModelScope.launch { updateRepository.check(auto = false) }
    }

    fun installUpdate() {
        updateRepository.installDownloaded()
    }

    fun dismissUpdate() {
        updateRepository.dismiss()
    }

    fun dismissNotice(id: Long) {
        _uiState.update { state ->
            if (state.notice?.id == id) state.copy(notice = null) else state
        }
    }

    private fun showNotice(message: String) {
        _uiState.update {
            it.copy(notice = HomeNotice(id = noticeIds.incrementAndGet(), message = message))
        }
    }

    private fun loadDevices(force: Boolean) {
        val cached = repository.devicesCache
        if (!force && cached.isNotEmpty()) {
            val ordered = orderStore.applyOrder(cached)
            _uiState.update { state ->
                val selected = proxySettings.deviceId
                state.copy(
                    devices = ordered,
                    selectedDeviceId = selected.takeIf { id -> ordered.any { it.id == id } },
                )
            }
            return
        }
        if (devicesJob?.isActive == true) return

        devicesJob = viewModelScope.launch {
            _uiState.update { it.copy(devicesLoading = true) }
            try {
                val snapshot = repository.loadAll()
                val ordered = orderStore.applyOrder(snapshot.devices)
                _uiState.update { state ->
                    val selected = proxySettings.deviceId
                    state.copy(
                        devices = ordered,
                        selectedDeviceId = selected.takeIf { id -> ordered.any { it.id == id } },
                        devicesLoading = false,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(devicesLoading = false) }
                showNotice(
                    wrenwayApp.getString(
                        R.string.home_notice_devices_failed,
                        error.message ?: "unknown",
                    ),
                )
            }
        }
    }

    private fun buildState(): HomeUiState {
        val appVersion = getAppVersion(wrenwayApp)

        return HomeUiState(
            checkUpdateEnabled = wrenwayApp.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getBoolean("check_update", true),
            currentAppVersionCode = appVersion.versionCode,
            systemInfo = SystemInfo(
                appVersion = "${appVersion.versionName} (${appVersion.versionCode})",
                deviceModel = resolveDeviceName(),
                androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            ),
            updateState = updateRepository.state.value,
            devices = repository.devicesCache,
            selectedDeviceId = proxySettings.deviceId.takeIf { it.isNotBlank() },
            proxyState = ProxyRuntime.state.value,
            proxyMode = proxySettings.mode,
            connectedSeconds = if (ProxyRuntime.state.value == ProxyState.Connected) {
                ((SystemClock.elapsedRealtime() - ProxyRuntime.connectedAtElapsed) / 1000)
                    .coerceAtLeast(0)
            } else {
                0
            },
            traffic = ProxyRuntime.traffic.value,
        )
    }

    private companion object {
        /** Foreground resume is frequent; do not query the API every time. */
        const val VERSION_CHECK_INTERVAL_MS = 30_000L

        /** Minimum spacing between two relay-driven reconnects. */
        const val VERSION_RECONNECT_COOLDOWN_MS = 60_000L
    }
}
