package com.wrenway.core.data

import com.wrenway.core.network.GitHubAssetDto
import com.wrenway.core.network.GitHubReleaseDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GitHubReleaseParserTest {

    @Test
    fun `parses semver tag and picks apk asset`() {
        val release = GitHubReleaseDto(
            tagName = "v2.0.1",
            body = "notes",
            assets = listOf(
                GitHubAssetDto(
                    name = "Wrenway_v2.0.1_20001.apk.sha256",
                    downloadUrl = "https://example.com/checksum",
                ),
                GitHubAssetDto(
                    name = "Wrenway_v2.0.1_20001.apk",
                    size = 100,
                    downloadUrl = "https://example.com/app.apk",
                    digest = "sha256:" + "a".repeat(64),
                ),
            ),
        )

        val parsed = GitHubReleaseParser.parse(release)!!
        assertEquals("2.0.1", parsed.versionName)
        assertEquals(20001, parsed.versionCode)
        assertEquals("https://example.com/app.apk", parsed.apk.downloadUrl)
    }

    @Test
    fun `rejects unsupported tag format`() {
        val release = GitHubReleaseDto(
            tagName = "latest",
            assets = listOf(GitHubAssetDto(name = "app.apk", downloadUrl = "https://example.com/app.apk")),
        )

        assertNull(GitHubReleaseParser.parse(release))
    }

    @Test
    fun `reads sha256 from digest and checksum text`() {
        val hash = "b".repeat(64)
        assertEquals(hash, GitHubReleaseParser.sha256FromDigest("sha256:$hash"))
        assertNull(GitHubReleaseParser.sha256FromDigest("md5:$hash"))
        assertEquals(hash, GitHubReleaseParser.sha256FromText("$hash  Wrenway.apk"))
        assertNull(GitHubReleaseParser.sha256FromText("not a checksum"))
    }

    @Test
    fun `picks the apk matching the device abi and its checksum`() {
        val universal = GitHubAssetDto(
            name = "Wrenway_v2.0.4_20004.apk",
            downloadUrl = "https://example.com/universal.apk",
        )
        val arm64 = GitHubAssetDto(
            name = "Wrenway_v2.0.4_20004-arm64-v8a.apk",
            downloadUrl = "https://example.com/arm64.apk",
        )
        val universalChecksum = GitHubAssetDto(
            name = "Wrenway_v2.0.4_20004.apk.sha256",
            downloadUrl = "https://example.com/universal.apk.sha256",
        )
        val arm64Checksum = GitHubAssetDto(
            name = "Wrenway_v2.0.4_20004-arm64-v8a.apk.sha256",
            downloadUrl = "https://example.com/arm64.apk.sha256",
        )
        val release = GitHubReleaseDto(
            tagName = "v2.0.4",
            assets = listOf(arm64, arm64Checksum, universal, universalChecksum),
        )

        val parsed = GitHubReleaseParser.parse(
            release,
            listOf("arm64-v8a", "armeabi-v7a", "armeabi"),
        )!!
        assertEquals(arm64, parsed.apk)
        assertEquals(arm64Checksum, GitHubReleaseParser.checksumAsset(release, parsed.apk))
    }

    @Test
    fun `falls back to universal apk when the device abi is missing`() {
        val universal = GitHubAssetDto(
            name = "Wrenway_v2.0.4_20004.apk",
            downloadUrl = "https://example.com/universal.apk",
        )
        val universalChecksum = GitHubAssetDto(
            name = "Wrenway_v2.0.4_20004.apk.sha256",
            downloadUrl = "https://example.com/universal.apk.sha256",
        )
        val arm64 = GitHubAssetDto(
            name = "Wrenway_v2.0.4_20004-arm64-v8a.apk",
            downloadUrl = "https://example.com/arm64.apk",
        )
        val release = GitHubReleaseDto(
            tagName = "v2.0.4",
            assets = listOf(arm64, universal, universalChecksum),
        )

        val parsed = GitHubReleaseParser.parse(release, listOf("x86_64"))!!
        assertEquals(universal, parsed.apk)
        assertEquals(universalChecksum, GitHubReleaseParser.checksumAsset(release, parsed.apk))
    }

    @Test
    fun `finds checksum asset`() {
        val apk = GitHubAssetDto(name = "app.apk")
        val checksum = GitHubAssetDto(
            name = "app.apk.sha256",
            downloadUrl = "https://example.com/checksum",
        )
        val release = GitHubReleaseDto(
            assets = listOf(apk, checksum),
        )

        assertEquals(checksum, GitHubReleaseParser.checksumAsset(release, apk))
    }
}
