package com.wrenway.app.ui.screen.licenses

data class LicenseComponent(
    val name: String,
    val version: String,
    val license: String,
    val copyright: String,
    val licenseAsset: String,
    val homepage: String,
)

/**
 * Third-party components bundled with the Wrenway Android client. Versions are
 * kept in sync with gradle/libs.versions.toml.
 */
val WrenwayLicenseComponents: List<LicenseComponent> = listOf(
    LicenseComponent(
        name = "Miuix",
        version = "0.9.4",
        license = "Apache-2.0",
        copyright = "Copyright compose-miuix-ui contributors",
        licenseAsset = "licenses/Apache-2.0.txt",
        homepage = "https://github.com/compose-miuix-ui/miuix",
    ),
    LicenseComponent(
        name = "Jetpack Compose / AndroidX",
        version = "2026.09.00 (BOM)",
        license = "Apache-2.0",
        copyright = "Copyright The Android Open Source Project",
        licenseAsset = "licenses/Apache-2.0.txt",
        homepage = "https://developer.android.com/jetpack/androidx",
    ),
    LicenseComponent(
        name = "Kotlin & kotlinx",
        version = "2.4.20 / coroutines 1.11.0 / serialization 1.11.0",
        license = "Apache-2.0",
        copyright = "Copyright JetBrains s.r.o. and Kotlin contributors",
        licenseAsset = "licenses/Apache-2.0.txt",
        homepage = "https://github.com/JetBrains/kotlin",
    ),
    LicenseComponent(
        name = "OkHttp",
        version = "5.5.0",
        license = "Apache-2.0",
        copyright = "Copyright Square, Inc.",
        licenseAsset = "licenses/Apache-2.0.txt",
        homepage = "https://github.com/square/okhttp",
    ),
    LicenseComponent(
        name = "AndroidSVG",
        version = "1.4",
        license = "Apache-2.0",
        copyright = "Copyright CAVEROCK",
        licenseAsset = "licenses/Apache-2.0.txt",
        homepage = "https://github.com/bigbadaboom/androidsvg",
    ),
    LicenseComponent(
        name = "ZXing core",
        version = "3.5.3",
        license = "Apache-2.0",
        copyright = "Copyright ZXing Authors",
        licenseAsset = "licenses/Apache-2.0.txt",
        homepage = "https://github.com/zxing/zxing",
    ),
    LicenseComponent(
        name = "zxing-android-embedded",
        version = "4.3.0",
        license = "Apache-2.0",
        copyright = "Copyright JourneyApps",
        licenseAsset = "licenses/Apache-2.0.txt",
        homepage = "https://github.com/journeyapps/zxing-android-embedded",
    ),
    LicenseComponent(
        name = "material-kolor",
        version = "5.0.1",
        license = "MIT",
        copyright = "Copyright Jordan Davis",
        licenseAsset = "licenses/MIT.txt",
        homepage = "https://github.com/jordond/materialkolor",
    ),
    LicenseComponent(
        name = "HiddenApiBypass",
        version = "6.1",
        license = "Apache-2.0",
        copyright = "Copyright LSPosed contributors",
        licenseAsset = "licenses/Apache-2.0.txt",
        homepage = "https://github.com/LSPosed/AndroidHiddenApiBypass",
    ),
    LicenseComponent(
        name = "CommonMark-java",
        version = "0.30.0",
        license = "BSD-2-Clause",
        copyright = "Copyright CommonMark Java contributors",
        licenseAsset = "licenses/BSD-2-Clause.txt",
        homepage = "https://github.com/commonmark/commonmark-java",
    ),
    LicenseComponent(
        name = "dashboard-icons",
        version = "main (2026-12)",
        license = "Apache-2.0",
        copyright = "Copyright Homarr Labs and dashboard-icons contributors",
        licenseAsset = "licenses/Apache-2.0.txt",
        homepage = "https://github.com/homarr-labs/dashboard-icons",
    ),
    LicenseComponent(
        name = "AndroidX Security Crypto / WebKit",
        version = "1.1.0-alpha06 / 1.17.0",
        license = "Apache-2.0",
        copyright = "Copyright The Android Open Source Project",
        licenseAsset = "licenses/Apache-2.0.txt",
        homepage = "https://developer.android.com/jetpack/androidx",
    ),
)
