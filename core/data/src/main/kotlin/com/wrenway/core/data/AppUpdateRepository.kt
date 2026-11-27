package com.wrenway.core.data

import com.wrenway.core.model.AppRelease
import com.wrenway.core.model.AppUpdateState
import com.wrenway.core.network.ApiException
import com.wrenway.core.network.WrenwayApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AppUpdateRepository(
    private val publicApi: WrenwayApi,
    private val updater: AppUpdater,
    private val currentVersionCode: Int,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(AppUpdateState())
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    suspend fun check(auto: Boolean) {
        val current = _state.value
        if (current.checking || current.downloading) return
        _state.update { it.copy(checking = true, error = null, upToDate = false) }
        try {
            val release: AppRelease = publicApi.appLatest().let {
                AppRelease(
                    versionName = it.versionName,
                    versionCode = it.versionCode,
                    notes = it.notes,
                    apkUrl = it.apkUrl,
                    sha256 = it.sha256,
                    sizeBytes = it.sizeBytes,
                    minVersionCode = it.minVersionCode,
                    publishedAt = it.publishedAt,
                )
            }
            val skipped = updater.skippedVersionCode()
            val available = release.versionCode > currentVersionCode && release.versionCode != skipped
            _state.update {
                it.copy(
                    checking = false,
                    visible = available || (!auto && !it.downloading),
                    release = release.takeIf { available },
                    upToDate = !available && !auto,
                )
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: ApiException) {
            _state.update {
                it.copy(
                    checking = false,
                    visible = !auto,
                    error = error.message ?: "检查更新失败",
                )
            }
        } catch (error: Exception) {
            _state.update {
                it.copy(
                    checking = false,
                    visible = !auto,
                    error = error.message ?: "检查更新失败",
                )
            }
        }
    }

    fun startUpdate() {
        val release = _state.value.release ?: return
        if (_state.value.downloading) return
        scope.launch {
            _state.update {
                it.copy(
                    downloading = true,
                    error = null,
                    downloadedBytes = 0,
                    totalBytes = release.sizeBytes,
                )
            }
            try {
                val file = updater.download(release) { downloaded, total ->
                    _state.update {
                        it.copy(downloadedBytes = downloaded, totalBytes = total)
                    }
                }
                _state.update { it.copy(downloading = false, visible = false) }
                updater.install(file)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.update {
                    it.copy(
                        downloading = false,
                        error = error.message ?: "更新失败，请重试",
                    )
                }
            }
        }
    }

    fun skipUpdate() {
        val versionCode = _state.value.release?.versionCode ?: return
        updater.skipVersion(versionCode)
        _state.update {
            it.copy(
                visible = false,
                upToDate = false,
                release = null,
                error = null,
            )
        }
    }

    fun dismiss() {
        _state.update {
            it.copy(
                visible = false,
                upToDate = false,
                error = null,
            )
        }
    }
}
