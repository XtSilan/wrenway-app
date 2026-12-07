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
        val abi: String,
    )

    private val abiNames = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")

    /**
     * Picks the APK for the device's preferred ABI order (for example
     * [android.os.Build.SUPPORTED_ABIS]). Falls back to the universal APK when
     * the release has no matching per-ABI asset.
     */
    fun parse(release: GitHubReleaseDto, preferredAbis: List<String> = emptyList()): Parsed? {
        val apk = selectApk(release, preferredAbis) ?: return null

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
            abi = abiNames.firstOrNull { apk.name.endsWith("-$it.apk", ignoreCase = true) }.orEmpty(),
        )
    }

    fun checksumAsset(release: GitHubReleaseDto, apk: GitHubAssetDto?): GitHubAssetDto? {
        val checksums = release.assets.filter {
            it.name.endsWith(".sha256", ignoreCase = true) && it.downloadUrl.isNotBlank()
        }
        return checksums.firstOrNull {
            apk != null && it.name.equals(apk.name + ".sha256", ignoreCase = true)
        } ?: checksums.firstOrNull()
    }

    private fun selectApk(
        release: GitHubReleaseDto,
        preferredAbis: List<String>,
    ): GitHubAssetDto? {
        val apks = release.assets.filter {
            it.name.endsWith(".apk", ignoreCase = true) && it.downloadUrl.isNotBlank()
        }
        preferredAbis.forEach { abi ->
            apks.firstOrNull { it.name.endsWith("-$abi.apk", ignoreCase = true) }?.let { return it }
        }
        return apks.firstOrNull { isUniversalApk(it.name) } ?: apks.firstOrNull()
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
