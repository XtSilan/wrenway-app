package com.wrenway.core.data

import android.os.Build
import com.wrenway.core.model.AppRelease
import com.wrenway.core.model.AppUpdateState
import com.wrenway.core.network.GitHubApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class AppUpdateRepository(
    private val github: GitHubApi,
    private val updater: AppUpdater,
    private val currentVersionCode: Int,
    private val supportedAbis: List<String> = Build.SUPPORTED_ABIS.toList(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(AppUpdateState())
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private var downloadedFile: java.io.File? = null
    private var dismissedVersionCode: Int? = null

    fun cleanup() {
        updater.cleanupOnStart()
        downloadedFile = null
    }

    suspend fun check(auto: Boolean) {
        val current = _state.value
        if (current.checking || current.downloading) return
        _state.update { it.copy(checking = true, error = null, upToDate = false) }
        try {
            val release = fetchLatestRelease()
            val skipped = updater.skippedVersionCode()
            val available = release.versionCode > currentVersionCode &&
                (!auto || release.versionCode != skipped) &&
                (!auto || release.versionCode != dismissedVersionCode)
            val cached = release.takeIf { available }?.let {
                withContext(Dispatchers.IO) { updater.cachedRelease(it) }
            }
            downloadedFile = cached
            _state.update {
                it.copy(
                    checking = false,
                    visible = available || (!auto && !it.downloading),
                    release = release.takeIf { available },
                    upToDate = !available && !auto,
                    downloaded = cached != null,
                )
            }
        } catch (error: CancellationException) {
            throw error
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

    private suspend fun fetchLatestRelease(): AppRelease {
        val release = github.latestRelease()
        val parsed = GitHubReleaseParser.parse(release, supportedAbis)
            ?: throw IOException("发布信息不完整或标签格式不支持")
        val sha256 = GitHubReleaseParser.sha256FromDigest(parsed.apk.digest)
            ?: GitHubReleaseParser.checksumAsset(release, parsed.apk)
                ?.let { github.downloadText(it.downloadUrl) }
                ?.let(GitHubReleaseParser::sha256FromText)
            ?: throw IOException("发布缺少 SHA-256 校验信息")

        return AppRelease(
            versionName = parsed.versionName,
            versionCode = parsed.versionCode,
            notes = release.body,
            apkUrl = parsed.apk.downloadUrl,
            sha256 = sha256,
            sizeBytes = parsed.apk.size,
            minVersionCode = 0,
            publishedAt = release.publishedAt,
        )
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
                downloadedFile = file
                _state.update {
                    it.copy(
                        downloading = false,
                        downloaded = true,
                        visible = true,
                        error = null,
                    )
                }
                runCatching { updater.install(file) }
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

    fun installDownloaded() {
        val release = _state.value.release ?: return
        val file = downloadedFile ?: updater.cachedRelease(release)
        if (file == null) {
            _state.update { it.copy(downloaded = false, error = "安装包已失效，请重新下载") }
            return
        }
        downloadedFile = file
        runCatching { updater.install(file) }.onFailure { error ->
            _state.update { it.copy(error = error.message ?: "无法启动安装") }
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
        dismissedVersionCode = _state.value.release?.versionCode
        _state.update {
            it.copy(
                visible = false,
                upToDate = false,
                error = null,
            )
        }
    }
}
