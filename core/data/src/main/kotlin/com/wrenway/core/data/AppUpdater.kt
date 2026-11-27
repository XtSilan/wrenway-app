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

    suspend fun download(
        release: AppRelease,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        cachedRelease(release)?.let { return@withContext it }
        val directory = updatesDirectory()
        val target = File(directory, "wrenway-app-${release.versionName}.apk")
        val partial = File(directory, target.name + ".part")
        val existing = if (partial.exists()) partial.length() else 0L
        cleanupOldFiles(directory, target.name)
        val request = Request.Builder()
            .url(release.apkUrl)
            .apply { if (existing > 0) header("Range", "bytes=$existing-") }
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code != 200 && response.code != 206) {
                throw IOException("下载失败: HTTP ${response.code}")
            }
            if (response.code == 200 && partial.exists()) {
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
        if (release.sha256.isNotBlank()) {
            val actual = sha256(partial)
            if (!actual.equals(release.sha256, ignoreCase = true)) {
                partial.delete()
                throw IOException("APK 校验失败，请重试")
            }
        }
        if (target.exists()) target.delete()
        if (!partial.renameTo(target)) {
            throw IOException("保存安装包失败")
        }
        target
    }

    fun cachedRelease(release: AppRelease): File? {
        val directory = updatesDirectory()
        val target = File(directory, "wrenway-app-${release.versionName}.apk")
        cleanupOldFiles(directory, target.name)
        if (!target.exists()) return null
        if (release.sha256.isNotBlank()) {
            val actual = runCatching { sha256(target) }.getOrNull()
            if (!actual.equals(release.sha256, ignoreCase = true)) {
                target.delete()
                return null
            }
        }
        return target
    }

    fun install(file: File) {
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
    }

    fun skippedVersionCode(): Int = prefs.getInt("skipped_version_code", 0)

    fun skipVersion(versionCode: Int) {
        prefs.edit().putInt("skipped_version_code", versionCode).apply()
    }

    private fun updatesDirectory(): File =
        File(context.cacheDir, "updates").apply { mkdirs() }

    private fun cleanupOldFiles(directory: File, keepName: String) {
        directory.listFiles()?.forEach { file ->
            if (file.name != keepName && file.name != "$keepName.part") {
                file.deleteRecursively()
            }
        }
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
}
