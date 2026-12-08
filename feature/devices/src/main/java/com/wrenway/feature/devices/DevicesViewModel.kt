package com.wrenway.feature.devices

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wrenway.core.data.WrenwayGraph
import com.wrenway.core.model.Device
import com.wrenway.core.model.DeviceShare
import com.wrenway.core.model.Subscription
import com.wrenway.core.model.TrafficHistory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class DeviceTrafficState(
    val range: UsageRange = UsageRange.DAY,
    val history: TrafficHistory? = null,
    val loading: Boolean = false,
    val error: String? = null,
)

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
    val updating: Boolean = false,
    val saving: Boolean = false,
    val deletingId: String? = null,
    val resettingId: String? = null,
    val pendingDeletion: Subscription? = null,
    val createdSubscription: Subscription? = null,
    val traffic: Map<String, DeviceTrafficState> = emptyMap(),
    val shares: Map<String, List<DeviceShare>> = emptyMap(),
    val sharesLoading: Set<String> = emptySet(),
    val createdShare: DeviceShare? = null,
)

private const val DELETE_UNDO_MILLIS = 4_000L

internal val UsageRange.apiValue: String
    get() = when (this) {
        UsageRange.DAY -> "24h"
        UsageRange.WEEK -> "7d"
        UsageRange.MONTH -> "30d"
    }

class DevicesViewModel : ViewModel() {
    private val repository = WrenwayGraph.container.repository
    private val orderStore = DeviceOrderStore(WrenwayGraph.container.appContext)

    private val _uiState = MutableStateFlow(DevicesUiState())
    val uiState: StateFlow<DevicesUiState> = _uiState.asStateFlow()

    private var pendingDelete: Subscription? = null
    private var pendingDeleteIndex = 0
    private var deleteJob: Job? = null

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
                val pendingDeletedId = _uiState.value.pendingDeletion?.id
                _uiState.update {
                    it.copy(
                        devices = devices,
                        subscriptions = snapshot.subscriptions.filterNot { sub ->
                            sub.id == pendingDeletedId
                        },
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

    fun ensureShares(deviceId: String) {
        if (_uiState.value.shares.containsKey(deviceId)) return
        loadShares(deviceId)
    }

    fun loadShares(deviceId: String) {
        if (deviceId in _uiState.value.sharesLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(sharesLoading = it.sharesLoading + deviceId) }
            try {
                val shares = repository.deviceShares(deviceId)
                _uiState.update {
                    it.copy(
                        shares = it.shares + (deviceId to shares),
                        sharesLoading = it.sharesLoading - deviceId,
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        sharesLoading = it.sharesLoading - deviceId,
                        error = error.message ?: "加载分享失败",
                    )
                }
            }
        }
    }

    fun createShare(deviceId: String) {
        viewModelScope.launch {
            try {
                val share = repository.createDeviceShare(deviceId)
                _uiState.update {
                    it.copy(
                        createdShare = share,
                        shares = it.shares + (deviceId to (it.shares[deviceId].orEmpty() + share)),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(error = error.message ?: "生成分享失败") }
            }
        }
    }

    fun dismissCreatedShare() {
        _uiState.update { it.copy(createdShare = null) }
    }

    fun updateShareStatus(deviceId: String, shareId: String, status: String) {
        viewModelScope.launch {
            try {
                val updated = repository.updateDeviceShare(shareId, status)
                _uiState.update {
                    it.copy(
                        shares = it.shares + (
                            deviceId to it.shares[deviceId].orEmpty().map { share ->
                                if (share.id == updated.id) updated else share
                            }
                            ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(error = error.message ?: "更新分享失败") }
            }
        }
    }

    fun deleteShare(deviceId: String, shareId: String) {
        viewModelScope.launch {
            try {
                repository.deleteDeviceShare(shareId)
                _uiState.update {
                    it.copy(
                        shares = it.shares + (
                            deviceId to it.shares[deviceId].orEmpty().filterNot { share ->
                                share.id == shareId
                            }
                            ),
                    )
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update { it.copy(error = error.message ?: "删除分享失败") }
            }
        }
    }

    /** Loads the traffic history once per detail visit; cached until the range changes. */
    fun ensureTraffic(deviceId: String) {
        val current = _uiState.value.traffic[deviceId]
        if (current?.history != null || current?.loading == true) return
        loadTraffic(deviceId, current?.range ?: UsageRange.DAY)
    }

    fun selectTrafficRange(deviceId: String, range: UsageRange) {
        val current = _uiState.value.traffic[deviceId]
        updateTraffic(deviceId) { it.copy(range = range) }
        if (current?.loading == true && current.range == range) return
        loadTraffic(deviceId, range)
    }

    fun retryTraffic(deviceId: String) {
        loadTraffic(deviceId, _uiState.value.traffic[deviceId]?.range ?: UsageRange.DAY)
    }

    private fun loadTraffic(deviceId: String, range: UsageRange) {
        updateTraffic(deviceId) { it.copy(range = range, loading = true, error = null) }
        viewModelScope.launch {
            try {
                val history = repository.trafficHistory(deviceId, range.apiValue)
                updateTraffic(deviceId) {
                    if (it.range == range) it.copy(history = history, loading = false, error = null) else it
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                updateTraffic(deviceId) {
                    it.copy(loading = false, error = error.message ?: "加载流量失败")
                }
            }
        }
    }

    private fun updateTraffic(deviceId: String, transform: (DeviceTrafficState) -> DeviceTrafficState) {
        _uiState.update { state ->
            val current = state.traffic[deviceId] ?: DeviceTrafficState()
            state.copy(traffic = state.traffic + (deviceId to transform(current)))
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
                        traffic = current.traffic - id,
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

    fun updateSubscription(
        id: String,
        name: String,
        trafficLimitBytes: Long?,
        uploadLimitMbps: Long,
        downloadLimitMbps: Long,
        onDone: (Boolean) -> Unit,
    ) {
        if (_uiState.value.updating) return
        viewModelScope.launch {
            _uiState.update { it.copy(updating = true, error = null) }
            try {
                val updated = repository.updateSubscription(
                    id,
                    name,
                    trafficLimitBytes,
                    uploadLimitMbps,
                    downloadLimitMbps,
                )
                _uiState.update { current ->
                    current.copy(
                        subscriptions = current.subscriptions.map { sub ->
                            if (sub.id == id) updated else sub
                        },
                        updating = false,
                    )
                }
                onDone(true)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(updating = false, error = error.message ?: "保存订阅失败")
                }
                onDone(false)
            }
        }
    }

    fun resetSubscriptionUsage(id: String, onDone: (Boolean) -> Unit = {}) {
        if (_uiState.value.resettingId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(resettingId = id, error = null) }
            try {
                val updated = repository.resetSubscriptionUsage(id)
                _uiState.update { current ->
                    current.copy(
                        subscriptions = current.subscriptions.map { sub ->
                            if (sub.id == id) updated else sub
                        },
                        resettingId = null,
                    )
                }
                onDone(true)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(resettingId = null, error = error.message ?: "重置订阅失败")
                }
                onDone(false)
            }
        }
    }

    /**
     * Removes the subscription from the list right away and defers the server
     * delete until the undo window closes, so "撤销" can restore it without
     * recreating the subscription (which would change its link).
     */
    fun deleteSubscription(subscription: Subscription) {
        val current = _uiState.value
        if (pendingDelete != null) {
            deleteJob?.cancel()
            deleteJob = null
            commitPendingDelete()
        }
        pendingDelete = subscription
        pendingDeleteIndex = current.subscriptions.indexOfFirst { it.id == subscription.id }
            .coerceAtLeast(0)
        deleteJob = viewModelScope.launch {
            delay(DELETE_UNDO_MILLIS)
            deleteJob = null
            commitPendingDelete()
        }
        _uiState.update {
            it.copy(
                subscriptions = it.subscriptions.filterNot { sub -> sub.id == subscription.id },
                pendingDeletion = subscription,
                error = null,
            )
        }
    }

    fun undoDeleteSubscription() {
        val pending = pendingDelete ?: return
        pendingDelete = null
        deleteJob?.cancel()
        deleteJob = null
        _uiState.update { state ->
            val restored = state.subscriptions.toMutableList().apply {
                if (none { it.id == pending.id }) {
                    add(pendingDeleteIndex.coerceIn(0, size), pending)
                }
            }
            state.copy(subscriptions = restored, pendingDeletion = null)
        }
    }

    private fun commitPendingDelete() {
        val pending = pendingDelete ?: return
        pendingDelete = null
        // Hide the undo bar as soon as the window closes; the server call below
        // continues in the background and restores the row if it fails.
        _uiState.update { state ->
            if (state.pendingDeletion?.id == pending.id) {
                state.copy(pendingDeletion = null)
            } else {
                state
            }
        }
        viewModelScope.launch {
            try {
                repository.deleteSubscription(pending.id)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update { state ->
                    val restored = state.subscriptions.toMutableList().apply {
                        if (none { it.id == pending.id }) {
                            add(pendingDeleteIndex.coerceIn(0, size), pending)
                        }
                    }
                    state.copy(
                        subscriptions = restored,
                        error = error.message ?: "删除订阅失败",
                    )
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
                        pairingError = error.message?.takeIf { message -> message.isNotBlank() }
                            ?: "配对失败，请重试",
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

    override fun onCleared() {
        val pending = pendingDelete
        pendingDelete = null
        deleteJob?.cancel()
        deleteJob = null
        if (pending != null) {
            // A deletion confirmed by the operator must still reach the server
            // if the activity is torn down inside the undo window.
            CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
                runCatching { repository.deleteSubscription(pending.id) }
            }
        }
        super.onCleared()
    }

    /** Drops cached devices so a different account never sees the previous list. */
    fun clear() {
        pendingDelete = null
        deleteJob?.cancel()
        deleteJob = null
        _uiState.value = DevicesUiState()
    }
}
