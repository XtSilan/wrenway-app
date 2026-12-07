package com.wrenway.core.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.wrenway.core.model.AppRelease
import kotlinx.coroutines.CancellationException
import java.io.IOException

/**
 * Downloads the update in the background so navigating away or leaving the app
 * does not lose progress. The partial file is resumed on the next attempt.
 */
class DownloadUpdateWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val release = releaseFrom(inputData) ?: return Result.failure()
        val updater = AppUpdater(applicationContext)
        setForeground(foregroundInfo())
        return try {
            updater.download(release) { downloaded, total ->
                // The progress callback is not a coroutine, so use the async
                // variant instead of the suspend setProgress.
                setProgressAsync(progressData(downloaded, total))
                notifyProgress(downloaded, total)
            }
            notifyCompleted(release)
            Result.success()
        } catch (error: CancellationException) {
            throw error
        } catch (error: ChecksumMismatchException) {
            if (runAttemptCount == 0) Result.retry() else Result.failure()
        } catch (error: ProtocolDownloadException) {
            if (runAttemptCount == 0) Result.retry() else Result.failure()
        } catch (error: TransientDownloadException) {
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        } catch (error: FatalDownloadException) {
            updater.discardPartial(release)
            Result.failure()
        } catch (error: IOException) {
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo = foregroundInfo()

    private fun foregroundInfo(): ForegroundInfo {
        ensureChannel()
        val notification = buildNotification(
            title = applicationContext.getString(R.string.update_download_channel),
            text = applicationContext.getString(R.string.update_download_starting),
            downloaded = 0L,
            total = 0L,
            ongoing = true,
        )
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    private fun notifyProgress(downloaded: Long, total: Long) {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(
            NOTIFICATION_ID,
            buildNotification(
                title = applicationContext.getString(R.string.update_download_channel),
                text = applicationContext.getString(
                    R.string.update_download_progress,
                    percent(downloaded, total),
                ),
                downloaded = downloaded,
                total = total,
                ongoing = true,
            ),
        )
    }

    private fun notifyCompleted(release: AppRelease) {
        ensureChannel()
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(
            COMPLETE_NOTIFICATION_ID,
            buildNotification(
                title = applicationContext.getString(R.string.update_download_complete_title),
                text = applicationContext.getString(
                    R.string.update_download_complete_text,
                    release.versionName.ifBlank { release.versionCode.toString() },
                ),
                downloaded = 0L,
                total = 0L,
                ongoing = false,
            ),
        )
    }

    private fun buildNotification(
        title: String,
        text: String,
        downloaded: Long,
        total: Long,
        ongoing: Boolean,
    ): Notification {
        val builder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
        if (ongoing && total > 0L) {
            builder.setProgress(100, percent(downloaded, total), false)
        }
        launchIntent()?.let(builder::setContentIntent)
        return builder.build()
    }

    private fun launchIntent(): PendingIntent? {
        val intent = applicationContext.packageManager
            .getLaunchIntentForPackage(applicationContext.packageName)
            ?: return null
        return PendingIntent.getActivity(
            applicationContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                applicationContext.getString(R.string.update_download_channel),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
    }

    private fun percent(downloaded: Long, total: Long): Int =
        if (total <= 0L) 0 else ((downloaded * 100) / total).toInt().coerceIn(0, 100)

    private fun releaseFrom(data: Data): AppRelease? {
        val versionCode = data.getInt(KEY_VERSION_CODE, 0)
        val url = data.getString(KEY_URL).orEmpty()
        val sha = data.getString(KEY_SHA).orEmpty()
        if (versionCode <= 0 || url.isBlank() || sha.isBlank()) return null
        return AppRelease(
            versionName = data.getString(KEY_VERSION_NAME).orEmpty(),
            versionCode = versionCode,
            notes = "",
            apkUrl = url,
            sha256 = sha,
            sizeBytes = data.getLong(KEY_SIZE, 0L),
            minVersionCode = 0,
            abi = data.getString(KEY_ABI).orEmpty(),
        )
    }

    companion object {
        const val WORK_NAME = "wrenway-app-update-download"
        const val KEY_VERSION_CODE = "version_code"
        const val KEY_VERSION_NAME = "version_name"
        const val KEY_URL = "url"
        const val KEY_SHA = "sha256"
        const val KEY_SIZE = "size"
        const val KEY_ABI = "abi"
        const val KEY_DOWNLOADED = "downloaded"
        const val KEY_TOTAL = "total"
        private const val CHANNEL_ID = "wrenway-update"
        private const val NOTIFICATION_ID = 4101
        private const val COMPLETE_NOTIFICATION_ID = 4102
        private const val MAX_ATTEMPTS = 3

        fun inputData(release: AppRelease): Data = workDataOf(
            KEY_VERSION_CODE to release.versionCode,
            KEY_VERSION_NAME to release.versionName,
            KEY_URL to release.apkUrl,
            KEY_SHA to release.sha256,
            KEY_SIZE to release.sizeBytes,
            KEY_ABI to release.abi,
        )

        fun progressData(downloaded: Long, total: Long): Data = workDataOf(
            KEY_DOWNLOADED to downloaded,
            KEY_TOTAL to total,
        )
    }
}
