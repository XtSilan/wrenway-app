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
import java.util.concurrent.TimeUnit

/** A partial APK file that can be resumed with an HTTP Range request. */
data class PartialDownload(
    val file: File,
    val downloadedBytes: Long,
    val totalBytes: Long,
)

sealed class DownloadException(message: String, cause: Throwable? = null) : IOException(message, cause)

/** Timeout, connection reset, stalled socket: keep the partial file and retry. */
class TransientDownloadException(message: String, cause: Throwable? = null) :
    DownloadException(message, cause)

/** Bad HTTP status or local storage failure: discard the partial file. */
class FatalDownloadException(
    val statusCode: Int?,
    message: String,
    cause: Throwable? = null,
) : DownloadException(message, cause)

/** 416 / Content-Range mismatch: the partial file cannot be trusted. */
class ProtocolDownloadException(message: String, cause: Throwable? = null) :
    DownloadException(message, cause)

/** The complete file failed SHA-256 verification. */
class ChecksumMismatchException(message: String, cause: Throwable? = null) :
    DownloadException(message, cause)

class AppUpdater(private val context: Context) {
    private val client = OkHttpClient.Builder()
        // readTimeout doubles as the stall watchdog: any socket that delivers no
        // bytes for 20 seconds is treated as a transient network failure.
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()
    private val prefs = context.getSharedPreferences("wrenway-update", Context.MODE_PRIVATE)

    /**
     * Keeps at most one partial and one complete update package. A package handed
     * to the installer is removed on the next process start.
     */
    fun cleanupOnStart() {
        val directory = updatesDirectory()
        if (prefs.getBoolean(KEY_PENDING_INSTALL, false)) {
            directory.listFiles()?.forEach { it.deleteRecursively() }
            clearAllMeta()
            return
        }

        val activeName = prefs.getString(KEY_ACTIVE_FILE, null)
        val activeFile = activeName?.let { File(directory, it) }
        val activeValid = activeFile != null &&
            activeFile.exists() &&
            activeMetaMatchesFile(activeFile) &&
            System.currentTimeMillis() - prefs.getLong(KEY_ACTIVE_UPDATED_AT, 0L) < PART_MAX_AGE_MS
        if (!activeValid) {
            activeFile?.delete()
            clearActiveMeta()
        }

        val cachedName = prefs.getString(KEY_CACHED_FILE, null)
        val cachedFile = cachedName?.let { File(directory, it) }
        val cachedValid = cachedFile != null &&
            cachedFile.exists() &&
            prefs.getInt(KEY_VERSION_CODE, 0) != 0
        if (!cachedValid) {
            cachedFile?.delete()
            if (cachedFile != null) clearCacheMeta()
        }

        val keep = buildSet {
            if (activeValid) activeFile?.let { add(it.name) }
            if (cachedValid) cachedFile?.let { add(it.name) }
        }
        directory.listFiles()?.forEach { file ->
            if (file.name !in keep) file.deleteRecursively()
        }
    }

    /** Returns the resumable partial for this release, if it is still valid. */
    fun resumeInfo(release: AppRelease): PartialDownload? {
        val part = partFile(release)
        if (!part.exists() || part.length() <= 0L) return null
        if (!activeMetaMatchesRelease(release, part)) return null
        val total = prefs.getLong(KEY_ACTIVE_TOTAL, 0L).takeIf { it > 0L } ?: release.sizeBytes
        if (total > 0L && part.length() > total) {
            discardPartial(release)
            return null
        }
        return PartialDownload(part, part.length(), total)
    }

    suspend fun download(
        release: AppRelease,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        cachedRelease(release)?.let { return@withContext it }

        val directory = updatesDirectory()
        val target = targetFile(release)
        val part = partFile(release)
        if (!activeMetaMatchesRelease(release, part)) {
            part.delete()
            beginActive(release, part)
        } else {
            prefs.edit().putLong(KEY_ACTIVE_UPDATED_AT, System.currentTimeMillis()).apply()
        }
        target.delete()

        var existing = if (part.exists()) part.length() else 0L
        var total = prefs.getLong(KEY_ACTIVE_TOTAL, 0L).takeIf { it > 0L } ?: release.sizeBytes
        if (total > 0L && existing > total) {
            part.delete()
            beginActive(release, part)
            existing = 0L
        }

        if (existing == 0L || total <= 0L || existing < total) {
            downloadRange(release, part, existing, total, onProgress)
        }

        prefs.edit().putLong(KEY_ACTIVE_UPDATED_AT, System.currentTimeMillis()).apply()
        total = prefs.getLong(KEY_ACTIVE_TOTAL, 0L).takeIf { it > 0L } ?: release.sizeBytes
        val length = part.length()
        if (total > 0L && length != total) {
            throw TransientDownloadException("下载未完成 ($length/$total)")
        }
        val actual = sha256(part)
        if (!actual.equals(release.sha256, ignoreCase = true)) {
            discardPartial(release)
            throw ChecksumMismatchException("APK 校验失败")
        }

        if (target.exists()) target.delete()
        if (!part.renameTo(target)) {
            throw FatalDownloadException(null, "保存安装包失败")
        }
        prefs.edit()
            .putInt(KEY_VERSION_CODE, release.versionCode)
            .putString(KEY_VERSION_NAME, release.versionName)
            .putString(KEY_SHA256, release.sha256)
            .putString(KEY_CACHED_FILE, target.name)
            .apply()
        clearActiveMeta()
        target
    }

    private fun downloadRange(
        release: AppRelease,
        part: File,
        existing: Long,
        initialTotal: Long,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ) {
        var total = initialTotal
        val builder = Request.Builder().url(release.apkUrl)
        if (existing > 0L) {
            builder.header("Range", "bytes=$existing-")
            val validator = prefs.getString(KEY_ACTIVE_ETAG, null)
                ?: prefs.getString(KEY_ACTIVE_LAST_MODIFIED, null)
            if (!validator.isNullOrBlank()) builder.header("If-Range", validator)
        }

        val response = try {
            client.newCall(builder.get().build()).execute()
        } catch (error: IOException) {
            throw TransientDownloadException("网络连接失败", error)
        }

        response.use { r ->
            when {
                r.code == 206 -> {
                    val range = DownloadProtocol.parseContentRange(r.header("Content-Range"))
                    if (range == null || range.start != existing ||
                        (range.total > 0L && total > 0L && range.total != total)
                    ) {
                        discardPartial(release)
                        throw ProtocolDownloadException("续传区间不匹配")
                    }
                    if (range.total > 0L) {
                        total = range.total
                        prefs.edit().putLong(KEY_ACTIVE_TOTAL, total).apply()
                    }
                }

                r.code == 200 -> {
                    if (existing > 0L) part.delete()
                    total = r.header("Content-Length")?.toLongOrNull()?.takeIf { it > 0L }
                        ?: release.sizeBytes
                    prefs.edit()
                        .putLong(KEY_ACTIVE_TOTAL, total)
                        .putString(KEY_ACTIVE_ETAG, r.header("ETag"))
                        .putString(KEY_ACTIVE_LAST_MODIFIED, r.header("Last-Modified"))
                        .apply()
                }

                r.code == 416 -> {
                    discardPartial(release)
                    throw ProtocolDownloadException("本地续传数据无效")
                }

                r.code in 400..499 -> {
                    discardPartial(release)
                    throw FatalDownloadException(r.code, "下载失败: HTTP ${r.code}")
                }

                r.code in 500..599 -> {
                    throw TransientDownloadException("服务器暂时不可用: HTTP ${r.code}")
                }

                else -> throw TransientDownloadException("下载失败: HTTP ${r.code}")
            }

            val append = r.code == 206
            val body = r.body ?: throw TransientDownloadException("下载响应为空")
            try {
                body.byteStream().use { input ->
                    FileOutputStream(part, append).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var downloaded = if (append) existing else 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total.takeIf { it > 0L } ?: downloaded)
                        }
                    }
                }
            } catch (error: IOException) {
                throw TransientDownloadException("网络中断", error)
            }
        }
    }

    /** Drops a partial that belongs to a different (older/newer) release. */
    fun pruneStalePartial(release: AppRelease) {
        val activeVersion = prefs.getInt(KEY_ACTIVE_VERSION_CODE, 0)
        if (activeVersion != 0 && activeVersion != release.versionCode) {
            prefs.getString(KEY_ACTIVE_FILE, null)?.let { File(updatesDirectory(), it).delete() }
            clearActiveMeta()
        }
    }

    fun discardPartial(release: AppRelease) {
        partFile(release).delete()
        if (prefs.getInt(KEY_ACTIVE_VERSION_CODE, 0) == release.versionCode &&
            prefs.getString(KEY_ACTIVE_ABI, "").orEmpty() == release.abi
        ) {
            clearActiveMeta()
        }
    }

    fun cachedRelease(release: AppRelease): File? {
        val name = prefs.getString(KEY_CACHED_FILE, null) ?: targetName(release)
        val target = File(updatesDirectory(), name)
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

    private fun beginActive(release: AppRelease, part: File) {
        prefs.edit()
            .putInt(KEY_ACTIVE_VERSION_CODE, release.versionCode)
            .putString(KEY_ACTIVE_ABI, release.abi)
            .putString(KEY_ACTIVE_URL, release.apkUrl)
            .putString(KEY_ACTIVE_SHA256, release.sha256)
            .putString(KEY_ACTIVE_FILE, part.name)
            .putLong(KEY_ACTIVE_TOTAL, release.sizeBytes)
            .putLong(KEY_ACTIVE_UPDATED_AT, System.currentTimeMillis())
            .remove(KEY_ACTIVE_ETAG)
            .remove(KEY_ACTIVE_LAST_MODIFIED)
            .apply()
    }

    private fun activeMetaMatchesRelease(release: AppRelease, part: File): Boolean =
        prefs.getInt(KEY_ACTIVE_VERSION_CODE, 0) == release.versionCode &&
            prefs.getString(KEY_ACTIVE_ABI, "").orEmpty() == release.abi &&
            prefs.getString(KEY_ACTIVE_URL, "") == release.apkUrl &&
            prefs.getString(KEY_ACTIVE_SHA256, "") == release.sha256 &&
            prefs.getString(KEY_ACTIVE_FILE, "") == part.name

    private fun activeMetaMatchesFile(file: File): Boolean =
        prefs.getString(KEY_ACTIVE_FILE, "") == file.name &&
            prefs.getInt(KEY_ACTIVE_VERSION_CODE, 0) != 0

    private fun targetName(release: AppRelease): String {
        val suffix = release.abi.takeIf { it.isNotBlank() }?.let { "-$it" }.orEmpty()
        return "wrenway-update-${release.versionCode}$suffix.apk"
    }

    private fun targetFile(release: AppRelease) = File(updatesDirectory(), targetName(release))

    private fun partFile(release: AppRelease) = File(updatesDirectory(), targetName(release) + ".part")

    private fun updatesDirectory(): File =
        File(context.cacheDir, "updates").apply { mkdirs() }

    private fun clearActiveMeta() {
        prefs.edit()
            .remove(KEY_ACTIVE_VERSION_CODE)
            .remove(KEY_ACTIVE_ABI)
            .remove(KEY_ACTIVE_URL)
            .remove(KEY_ACTIVE_SHA256)
            .remove(KEY_ACTIVE_FILE)
            .remove(KEY_ACTIVE_TOTAL)
            .remove(KEY_ACTIVE_ETAG)
            .remove(KEY_ACTIVE_LAST_MODIFIED)
            .remove(KEY_ACTIVE_UPDATED_AT)
            .apply()
    }

    private fun clearCacheMeta() {
        prefs.edit()
            .remove(KEY_VERSION_CODE)
            .remove(KEY_VERSION_NAME)
            .remove(KEY_SHA256)
            .remove(KEY_CACHED_FILE)
            .apply()
    }

    private fun clearAllMeta() {
        clearActiveMeta()
        clearCacheMeta()
        prefs.edit().remove(KEY_PENDING_INSTALL).apply()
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
        const val KEY_VERSION_CODE = "cached_version_code"
        const val KEY_VERSION_NAME = "cached_version_name"
        const val KEY_SHA256 = "cached_sha256"
        const val KEY_CACHED_FILE = "cached_file_name"
        const val KEY_ACTIVE_VERSION_CODE = "active_version_code"
        const val KEY_ACTIVE_ABI = "active_abi"
        const val KEY_ACTIVE_URL = "active_url"
        const val KEY_ACTIVE_SHA256 = "active_sha256"
        const val KEY_ACTIVE_FILE = "active_file_name"
        const val KEY_ACTIVE_TOTAL = "active_total_bytes"
        const val KEY_ACTIVE_ETAG = "active_etag"
        const val KEY_ACTIVE_LAST_MODIFIED = "active_last_modified"
        const val KEY_ACTIVE_UPDATED_AT = "active_updated_at"
        const val KEY_PENDING_INSTALL = "pending_install"
        const val KEY_SKIPPED_VERSION_CODE = "skipped_version_code"
        const val PART_MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
    }
}
