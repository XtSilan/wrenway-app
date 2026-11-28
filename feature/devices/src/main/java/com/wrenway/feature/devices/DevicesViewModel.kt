package com.wrenway.feature.devices

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wrenway.core.data.WrenwayGraph
import com.wrenway.core.model.Device
import com.wrenway.core.model.Subscription
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class DevicesUiState(
    val devices: List<Device> = emptyList(),
    val subscriptions: List<Subscription> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val loadedOnce: Boolean = false,
    val error: String? = null,
    val pairing: Boolean = false,
    val pairingError: String? = null,
    val creating: Boolean = false,
    val saving: Boolean = false,
    val deletingId: String? = null,
    val createdSubscription: Subscription? = null,
)

class DevicesViewModel : ViewModel() {
    private val repository = WrenwayGraph.container.repository
    private val orderStore = DeviceOrderStore(WrenwayGraph.container.appContext)

    private val _uiState = MutableStateFlow(DevicesUiState())
    val uiState: StateFlow<DevicesUiState> = _uiState.asStateFlow()

    fun ensureLoaded() {
        val state = _uiState.value
        if (!state.loadedOnce && !state.loading && !state.refreshing) {
            refresh()
        }
    }

    fun refresh() {
        if (_uiState.value.refreshing) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    refreshing = true,
                    loading = it.devices.isEmpty(),
                    error = null,
                )
            }
            try {
                val snapshot = repository.loadAll()
                val devices = orderStore.applyOrder(snapshot.devices)
                _uiState.update {
                    it.copy(
                        devices = devices,
                        subscriptions = snapshot.subscriptions,
                        loading = false,
                        refreshing = false,
                        loadedOnce = true,
                        error = null,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = error.message ?: "刷新失败",
                    )
                }
            }
        }
    }

    fun moveDevice(from: Int, to: Int) {
        val devices = _uiState.value.devices
        if (from !in devices.indices || to !in devices.indices || from == to) return
        val reordered = devices.toMutableList().apply {
            add(to, removeAt(from))
        }
        orderStore.save(reordered.map { it.id })
        _uiState.update { it.copy(devices = reordered) }
    }

    fun renameDevice(id: String, agentName: String, agentId: String, onDone: (Boolean) -> Unit) {
        if (_uiState.value.saving) return
        viewModelScope.launch {
            _uiState.update { it.copy(saving = true, error = null) }
            try {
                val updated = repository.updateDevice(id, agentName, agentId)
                _uiState.update { current ->
                    current.copy(
                        devices = current.devices.map { if (it.id == id) updated else it },
                        saving = false,
                    )
                }
                onDone(true)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(saving = false, error = error.message ?: "保存设备失败")
                }
                onDone(false)
            }
        }
    }

    fun deleteDevice(id: String) {
        if (_uiState.value.deletingId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(deletingId = id, error = null) }
            try {
                repository.deleteDevice(id)
                _uiState.update { current ->
                    current.copy(
                        devices = current.devices.filterNot { it.id == id },
                        subscriptions = current.subscriptions.filterNot { it.deviceId == id },
                        deletingId = null,
                    )
                }
                orderStore.save(_uiState.value.devices.map { it.id })
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(deletingId = null, error = error.message ?: "删除设备失败")
                }
            }
        }
    }

    fun createSubscription(
        deviceId: String,
        name: String,
        trafficLimitBytes: Long?,
        uploadLimitMbps: Long,
        downloadLimitMbps: Long,
    ) {
        if (_uiState.value.creating) return
        viewModelScope.launch {
            _uiState.update { it.copy(creating = true, error = null) }
            try {
                val subscription = repository.createSubscription(
                    deviceId,
                    name,
                    trafficLimitBytes,
                    uploadLimitMbps,
                    downloadLimitMbps,
                )
                _uiState.update {
                    it.copy(
                        subscriptions = listOf(subscription) + it.subscriptions,
                        creating = false,
                        createdSubscription = subscription,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(creating = false, error = error.message ?: "创建订阅失败")
                }
            }
        }
    }

    fun clearCreatedSubscription() {
        _uiState.update { it.copy(createdSubscription = null) }
    }

    fun pairDevice(
        sessionId: String,
        code: String?,
        secret: String?,
        deviceName: String?,
        onCreated: (Device) -> Unit,
    ) {
        if (_uiState.value.pairing) return
        viewModelScope.launch {
            _uiState.update { it.copy(pairing = true, pairingError = null) }
            try {
                val device = repository.claimPairing(sessionId, code, secret, deviceName)
                _uiState.update {
                    it.copy(
                        devices = listOf(device) + it.devices.filterNot { item -> item.id == device.id },
                        pairing = false,
                        pairingError = null,
                    )
                }
                orderStore.save(_uiState.value.devices.map { it.id })
                onCreated(device)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        pairing = false,
                        pairingError = error.message ?: "配对失败，请重试",
                    )
                }
            }
        }
    }

    fun touchPairing(sessionId: String) {
        viewModelScope.launch {
            runCatching { repository.touchPairing(sessionId) }
        }
    }

    fun approveQrLogin(sessionId: String, secret: String, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                repository.approveQrLogin(sessionId, secret)
                onDone(null)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                onDone(error.message ?: "确认登录失败")
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }

    /** Drops cached devices so a different account never sees the previous list. */
    fun clear() {
        _uiState.value = DevicesUiState()
    }
}
