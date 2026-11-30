package com.wrenway.app.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.wrenway.app.R
import com.wrenway.app.wrenwayApp
import com.wrenway.app.ui.screen.home.HomeNotice
import com.wrenway.app.ui.screen.home.HomeUiState
import com.wrenway.app.ui.screen.home.SystemInfo
import com.wrenway.core.data.IpInfoRepository
import com.wrenway.core.data.WrenwayGraph
import com.wrenway.core.designsystem.util.getAppVersion
import com.wrenway.core.designsystem.util.resolveDeviceName
import com.wrenway.core.model.Device
import com.wrenway.core.model.DeviceStatus
import com.wrenway.feature.devices.DeviceOrderStore
import com.wrenway.proxy.ProxyController
import com.wrenway.proxy.ProxyMode
import com.wrenway.proxy.ProxyRuntime
import com.wrenway.proxy.ProxySettings
import com.wrenway.proxy.ProxyState
import java.util.concurrent.atomic.AtomicLong

class HomeViewModel : ViewModel() {

    private val updateRepository = WrenwayGraph.container.updateRepository
    private val repository = WrenwayGraph.container.repository
    private val proxySettings = ProxySettings(wrenwayApp)
    private val orderStore = DeviceOrderStore(WrenwayGraph.container.appContext)
    private val ipInfoRepository = IpInfoRepository()

    private val _uiState = MutableStateFlow(buildState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var refreshJob: Job? = null
    private var devicesJob: Job? = null
    private var ipInfoJob: Job? = null
    private val noticeIds = AtomicLong()
    private var lastFailure: String? = null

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
                } else {
                    lastFailure = null
                }

                when (proxy) {
                    ProxyState.Connected -> {
                        refreshIpInfo()
                        while (isActive) {
                            val elapsed =
                                (SystemClock.elapsedRealtime() - ProxyRuntime.connectedAtElapsed) / 1000
                            val transport = withContext(Dispatchers.IO) {
                                ProxyController.currentTransportLabel()
                            }.orEmpty()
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

    fun selectDevice(device: Device) {
        val state = _uiState.value
        if (state.connected || state.connecting) {
            showNotice(wrenwayApp.getString(R.string.home_notice_disconnect_first))
            return
        }
        proxySettings.deviceId = device.id
        _uiState.update { it.copy(selectedDeviceId = device.id) }
    }

    fun onCapsuleClick(requestPermission: (Intent) -> Unit) {
        val state = _uiState.value
        if (state.connected || state.connecting) {
            ProxyController.stop(wrenwayApp)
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
                val yaml = repository.fetchDeviceProfile(device)
                if (!yaml.contains("proxies:")) {
                    showNotice(wrenwayApp.getString(R.string.home_notice_profile_invalid))
                    return@launch
                }
                ProxyController.connect(wrenwayApp, yaml, state.proxyMode, device.id)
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
}
