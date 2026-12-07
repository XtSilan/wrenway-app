package com.wrenway.core.data

import android.content.Context
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.wrenway.core.model.AppRelease
import com.wrenway.core.model.AppUpdateErrorKind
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
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

class AppUpdateRepository(
    context: Context,
    private val github: GitHubApi,
    private val updater: AppUpdater,
    private val currentVersionCode: Int,
    private val supportedAbis: List<String> = Build.SUPPORTED_ABIS.toList(),
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val workManager = WorkManager.getInstance(context.applicationContext)
    private val _state = MutableStateFlow(AppUpdateState())
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private var downloadedFile: File? = null
    private var dismissedVersionCode: Int? = null

    init {
        observeWork()
    }

    fun cleanup() {
        updater.cleanupOnStart()
        downloadedFile = null
    }

    suspend fun check(auto: Boolean) {
        val current = _state.value
        if (current.checking || current.downloading) return
        _state.update { it.copy(checking = true, error = null, errorKind = null, upToDate = false) }
        try {
            val release = fetchLatestRelease()
            withContext(Dispatchers.IO) {
                updater.cleanupOnStart()
                updater.pruneStalePartial(release)
            }
            val skipped = updater.skippedVersionCode()
            val available = release.versionCode > currentVersionCode &&
                (!auto || release.versionCode != skipped) &&
                (!auto || release.versionCode != dismissedVersionCode)
            val cached = release.takeIf { available }?.let {
                withContext(Dispatchers.IO) { updater.cachedRelease(it) }
            }
            val partial = release.takeIf { available && cached == null }?.let {
                withContext(Dispatchers.IO) { updater.resumeInfo(it) }
            }
            downloadedFile = cached
            _state.update {
                it.copy(
                    checking = false,
                    visible = available || (!auto && !it.downloading),
                    release = release.takeIf { available },
                    upToDate = !available && !auto,
                    downloaded = cached != null,
                    paused = partial != null,
                    resumable = partial != null,
                    downloadedBytes = cached?.length() ?: partial?.downloadedBytes ?: 0L,
                    totalBytes = release.sizeBytes,
                    error = null,
                    errorKind = null,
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
                    errorKind = AppUpdateErrorKind.NETWORK,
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
            abi = parsed.abi,
        )
    }

    fun startUpdate() {
        val state = _state.value
        val release = state.release ?: return
        if (state.downloading) return
        if (state.downloaded) {
            installDownloaded()
            return
        }
        _state.update {
            it.copy(
                downloading = true,
                paused = false,
                resumable = false,
                downloaded = false,
                error = null,
                errorKind = null,
            )
        }
        val request = OneTimeWorkRequestBuilder<DownloadUpdateWorker>()
            .setInputData(DownloadUpdateWorker.inputData(release))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 5, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(
            DownloadUpdateWorker.WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    private fun observeWork() {
        scope.launch {
            workManager
                .getWorkInfosForUniqueWorkFlow(DownloadUpdateWorker.WORK_NAME)
                .collect { infos ->
                    infos.firstOrNull()?.let(::handleWorkInfo)
                }
        }
    }

    private fun handleWorkInfo(info: WorkInfo) {
        when (info.state) {
            WorkInfo.State.RUNNING, WorkInfo.State.ENQUEUED -> {
                val downloaded = info.progress.getLong(DownloadUpdateWorker.KEY_DOWNLOADED, 0L)
                val total = info.progress.getLong(DownloadUpdateWorker.KEY_TOTAL, 0L)
                _state.update {
                    it.copy(
                        downloading = true,
                        paused = false,
                        resumable = false,
                        downloadedBytes = downloaded,
                        totalBytes = total.takeIf { value -> value > 0L } ?: it.totalBytes,
                    )
                }
            }

            WorkInfo.State.SUCCEEDED -> {
                val release = _state.value.release ?: return
                val file = updater.cachedRelease(release) ?: return
                downloadedFile = file
                _state.update {
                    it.copy(
                        downloading = false,
                        paused = false,
                        resumable = false,
                        downloaded = true,
                        visible = true,
                        downloadedBytes = file.length(),
                        totalBytes = file.length(),
                        error = null,
                        errorKind = null,
                    )
                }
            }

            WorkInfo.State.FAILED -> {
                val release = _state.value.release ?: return
                val partial = updater.resumeInfo(release)
                _state.update {
                    it.copy(
                        downloading = false,
                        paused = partial != null,
                        resumable = partial != null,
                        downloadedBytes = partial?.downloadedBytes ?: 0L,
                        totalBytes = partial?.totalBytes?.takeIf { value -> value > 0L }
                            ?: it.totalBytes,
                        error = if (partial != null) "网络中断，下载已暂停" else "下载失败，请重试",
                        errorKind = if (partial != null) {
                            AppUpdateErrorKind.NETWORK
                        } else {
                            AppUpdateErrorKind.HTTP
                        },
                    )
                }
            }

            WorkInfo.State.CANCELLED -> {
                _state.update { it.copy(downloading = false, paused = false, resumable = false) }
            }

            else -> Unit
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
        val release = _state.value.release ?: return
        updater.skipVersion(release.versionCode)
        workManager.cancelUniqueWork(DownloadUpdateWorker.WORK_NAME)
        scope.launch {
            withContext(Dispatchers.IO) { updater.discardPartial(release) }
        }
        _state.update {
            it.copy(
                visible = false,
                upToDate = false,
                paused = false,
                resumable = false,
                release = null,
                error = null,
                errorKind = null,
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
                errorKind = null,
            )
        }
    }
}
