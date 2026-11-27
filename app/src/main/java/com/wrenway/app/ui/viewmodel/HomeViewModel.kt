package com.wrenway.app.ui.viewmodel

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.wrenway.app.wrenwayApp
import com.wrenway.app.ui.screen.home.HomeUiState
import com.wrenway.app.ui.screen.home.SystemInfo
import com.wrenway.core.data.WrenwayGraph
import com.wrenway.core.designsystem.util.LatestVersionInfo
import com.wrenway.core.designsystem.util.getAppVersion
import com.wrenway.core.designsystem.util.resolveDeviceName

class HomeViewModel : ViewModel() {

    private val updateRepository = WrenwayGraph.container.updateRepository
    private val _uiState = MutableStateFlow(buildState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()
    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            updateRepository.state.collect { update ->
                _uiState.update {
                    it.copy(
                        latestVersionInfo = update.release?.let { release ->
                            LatestVersionInfo(
                                versionCode = release.versionCode,
                                downloadUrl = release.apkUrl,
                                changelog = release.notes,
                            )
                        } ?: LatestVersionInfo(),
                    )
                }
            }
        }
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val baseState = withContext(Dispatchers.IO) { buildState() }
            _uiState.update {
                it.copy(
                    checkUpdateEnabled = baseState.checkUpdateEnabled,
                    currentAppVersionCode = baseState.currentAppVersionCode,
                    systemInfo = baseState.systemInfo,
                )
            }
            if (baseState.checkUpdateEnabled) {
                updateRepository.check(auto = true)
            }
        }
    }

    fun startUpdate() {
        updateRepository.startUpdate()
    }

    private fun buildState(): HomeUiState {
        val appVersion = getAppVersion(wrenwayApp)

        return HomeUiState(
            checkUpdateEnabled = wrenwayApp.getSharedPreferences("settings", Context.MODE_PRIVATE)
                .getBoolean("check_update", true),
            latestVersionInfo = LatestVersionInfo(),
            currentAppVersionCode = appVersion.versionCode,
            systemInfo = SystemInfo(
                appVersion = "${appVersion.versionName} (${appVersion.versionCode})",
                deviceModel = resolveDeviceName(),
                androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            ),
        )
    }
}
