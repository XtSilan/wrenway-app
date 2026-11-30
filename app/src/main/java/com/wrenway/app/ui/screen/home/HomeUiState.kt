package com.wrenway.app.ui.screen.home

import androidx.compose.runtime.Immutable
import com.wrenway.core.model.AppUpdateState
import com.wrenway.core.model.Device
import com.wrenway.core.model.IpInfo
import com.wrenway.proxy.ProxyMode
import com.wrenway.proxy.ProxyState
import com.wrenway.proxy.ProxyTraffic

@Immutable
data class HomeUiState(
    val checkUpdateEnabled: Boolean = true,
    val currentAppVersionCode: Long = 0,
    val systemInfo: SystemInfo = SystemInfo("", "", ""),
    val updateState: AppUpdateState = AppUpdateState(),
    val devices: List<Device> = emptyList(),
    val selectedDeviceId: String? = null,
    val devicesLoading: Boolean = false,
    val proxyState: ProxyState = ProxyState.Disconnected,
    val proxyMode: ProxyMode = ProxyMode.GLOBAL,
    val actionLoading: Boolean = false,
    val notice: HomeNotice? = null,
    val connectedSeconds: Long = 0,
    val activeTransport: String = "",
    val traffic: ProxyTraffic = ProxyTraffic(),
    val ipInfo: IpInfo? = null,
    val ipInfoLoading: Boolean = false,
) {
    val selectedDevice: Device?
        get() = devices.firstOrNull { it.id == selectedDeviceId }

    val connected: Boolean
        get() = proxyState == ProxyState.Connected

    val connecting: Boolean
        get() = proxyState == ProxyState.Connecting || actionLoading

    val hasUpdate: Boolean
        get() = updateState.release != null
}

@Immutable
data class HomeNotice(
    val id: Long,
    val message: String,
)

@Immutable
data class HomeActions(
    val onOpenUrl: (String) -> Unit,
    val onStartUpdate: () -> Unit,
    val onInstallUpdate: () -> Unit,
    val onRetryUpdate: () -> Unit,
    val onSelectDevice: (Device) -> Unit,
    val onConnectClick: () -> Unit,
    val onSwitchMode: (ProxyMode) -> Unit,
    val onDismissNotice: (Long) -> Unit,
    val onDismissUpdate: () -> Unit,
)
