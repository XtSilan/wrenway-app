package com.wrenway.core.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.wrenway.core.model.AppRelease
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

class AppUpdater(private val context: Context) {
    private val client = OkHttpClient.Builder().build()
    private val prefs = context.getSharedPreferences("wrenway-update", Context.MODE_PRIVATE)

    /**
     * Keeps at most one update package. A package marked as handed to the installer is
     * removed on the next process start, so a finished install never leaves stale APKs.
     */
    fun cleanupOnStart() {
        val directory = updatesDirectory()
        if (prefs.getBoolean(KEY_PENDING_INSTALL, false)) {
            directory.listFiles()?.forEach { it.deleteRecursively() }
            clearCacheMeta()
            prefs.edit().remove(KEY_PENDING_INSTALL).apply()
            return
        }

        directory.listFiles()?.forEach { file ->
            if (file.name != APK_NAME && file.name != PART_NAME) {
                file.deleteRecursively()
            }
        }
        val part = File(directory, PART_NAME)
        val partVersion = prefs.getInt(KEY_PART_VERSION_CODE, 0)
        if (part.exists() && partVersion == 0) {
            part.delete()
        }
    }

    suspend fun download(
        release: AppRelease,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        cachedRelease(release)?.let { return@withContext it }

        val directory = updatesDirectory()
        val target = File(directory, APK_NAME)
        val partial = File(directory, PART_NAME)

        directory.listFiles()?.forEach { file ->
            if (file.name != APK_NAME && file.name != PART_NAME) {
                file.deleteRecursively()
            }
        }

        val canResume = prefs.getInt(KEY_PART_VERSION_CODE, 0) == release.versionCode &&
            partial.exists() && partial.length() > 0
        if (!canResume) {
            partial.delete()
            prefs.edit().putInt(KEY_PART_VERSION_CODE, release.versionCode).apply()
        }
        target.delete()

        val existing = if (canResume) partial.length() else 0L
        val request = Request.Builder()
            .url(release.apkUrl)
            .apply { if (existing > 0) header("Range", "bytes=$existing-") }
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code != 200 && response.code != 206) {
                throw IOException("下载失败: HTTP ${response.code}")
            }
            if (response.code == 200 && existing > 0) {
                partial.delete()
            }
            val body = response.body ?: throw IOException("下载失败: 响应为空")
            val total = release.sizeBytes.takeIf { it > 0 }
                ?: (existing + body.contentLength())
            var downloaded = if (response.code == 206) existing else 0L
            body.byteStream().use { input ->
                FileOutputStream(partial, response.code == 206).use { output ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        onProgress(downloaded, total.takeIf { it > 0 } ?: downloaded)
                    }
                }
            }
        }

        val actual = sha256(partial)
        if (!actual.equals(release.sha256, ignoreCase = true)) {
            partial.delete()
            prefs.edit().remove(KEY_PART_VERSION_CODE).apply()
            throw IOException("APK 校验失败，请重试")
        }

        if (target.exists()) target.delete()
        if (!partial.renameTo(target)) {
            throw IOException("保存安装包失败")
        }
        prefs.edit()
            .putInt(KEY_VERSION_CODE, release.versionCode)
            .putString(KEY_VERSION_NAME, release.versionName)
            .putString(KEY_SHA256, release.sha256)
            .remove(KEY_PART_VERSION_CODE)
            .apply()
        target
    }

    fun cachedRelease(release: AppRelease): File? {
        val target = File(updatesDirectory(), APK_NAME)
        val cachedVersion = prefs.getInt(KEY_VERSION_CODE, 0)
        if (!target.exists() || cachedVersion != release.versionCode) {
            if (target.exists()) target.delete()
            clearCacheMeta()
            return null
        }
        val actual = runCatching { sha256(target) }.getOrNull()
        if (actual == null || !actual.equals(release.sha256, ignoreCase = true)) {
            target.delete()
            clearCacheMeta()
            return null
        }
        return target
    }

    fun install(file: File) {
        if (!file.exists()) {
            throw IOException("安装包已不存在，请重新下载")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
        prefs.edit().putBoolean(KEY_PENDING_INSTALL, true).apply()
    }

    fun skippedVersionCode(): Int = prefs.getInt(KEY_SKIPPED_VERSION_CODE, 0)

    fun skipVersion(versionCode: Int) {
        prefs.edit().putInt(KEY_SKIPPED_VERSION_CODE, versionCode).apply()
    }

    private fun updatesDirectory(): File =
        File(context.cacheDir, "updates").apply { mkdirs() }

    private fun clearCacheMeta() {
        prefs.edit()
            .remove(KEY_VERSION_CODE)
            .remove(KEY_VERSION_NAME)
            .remove(KEY_SHA256)
            .remove(KEY_PART_VERSION_CODE)
            .apply()
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val APK_NAME = "wrenway-update.apk"
        const val PART_NAME = "wrenway-update.apk.part"
        const val KEY_VERSION_CODE = "cached_version_code"
        const val KEY_VERSION_NAME = "cached_version_name"
        const val KEY_SHA256 = "cached_sha256"
        const val KEY_PART_VERSION_CODE = "part_version_code"
        const val KEY_PENDING_INSTALL = "pending_install"
        const val KEY_SKIPPED_VERSION_CODE = "skipped_version_code"
    }
}
