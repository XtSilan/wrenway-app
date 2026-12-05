package com.wrenway.core.data

import com.wrenway.core.network.GitHubAssetDto
import com.wrenway.core.network.GitHubReleaseDto

internal object GitHubReleaseParser {
    private val tagPattern = Regex("^[vV]?(\\d+)\\.(\\d+)\\.(\\d+)$")
    private val shaPattern = Regex("[A-Fa-f0-9]{64}")
    private val digestPrefix = "sha256:"

    data class Parsed(
        val versionName: String,
        val versionCode: Int,
        val apk: GitHubAssetDto,
    )

    fun parse(release: GitHubReleaseDto): Parsed? {
        // Prefer the universal APK when the release also carries per-ABI
        // assets, so every device can install the same update package.
        val apk = release.assets.firstOrNull {
            isUniversalApk(it.name) && it.downloadUrl.isNotBlank()
        } ?: release.assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true) && it.downloadUrl.isNotBlank()
        } ?: return null

        val match = tagPattern.find(release.tagName.trim()) ?: return null
        val (major, minor, patch) = match.destructured
        val versionCode = major.toIntOrNull()?.let { majorCode ->
            val minorCode = minor.toIntOrNull() ?: return null
            val patchCode = patch.toIntOrNull() ?: return null
            majorCode * 10000 + minorCode * 100 + patchCode
        } ?: return null

        return Parsed(
            versionName = "$major.$minor.$patch",
            versionCode = versionCode,
            apk = apk,
        )
    }

    fun checksumAsset(release: GitHubReleaseDto): GitHubAssetDto? {
        val checksums = release.assets.filter {
            it.name.endsWith(".sha256", ignoreCase = true) && it.downloadUrl.isNotBlank()
        }
        val apk = parse(release)?.apk
        return checksums.firstOrNull {
            apk != null && it.name.equals(apk.name + ".sha256", ignoreCase = true)
        } ?: checksums.firstOrNull()
    }

    private fun isUniversalApk(name: String): Boolean {
        if (!name.endsWith(".apk", ignoreCase = true)) return false
        val lower = name.lowercase()
        return listOf("-arm64-v8a", "-armeabi-v7a", "-x86", "-x86_64").none { lower.contains(it) }
    }

    fun sha256FromDigest(digest: String?): String? {
        val value = digest?.trim()?.takeIf { it.startsWith(digestPrefix, ignoreCase = true) }
            ?.substring(digestPrefix.length)
            ?: return null
        return value.takeIf { shaPattern.matches(it) }
    }

    fun sha256FromText(text: String): String? = shaPattern.find(text)?.value
}
