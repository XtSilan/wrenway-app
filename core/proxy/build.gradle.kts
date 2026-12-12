@file:Suppress("UnstableApiUsage")

import java.net.URI
import java.security.MessageDigest

import org.gradle.api.GradleException

plugins {
    alias(libs.plugins.agp.lib)
    alias(libs.plugins.kotlin.serialization)
    id("kotlin-parcelize")
}

// The Clash/Mihomo core is a ~240 MB prebuilt Go shared library. Keep it out
// of Git and fetch the pinned archive during the build instead. Bump the URL
// and SHA-256 together when the core is upgraded. For offline builds, pass
// -PproxyCoreZip=/absolute/path/wrenway-proxy-core-cmfa-2.11.38.zip.
//
// Built from source (no APK extraction): ClashMetaForAndroid v2.11.38 core
// module (cfa/native) with its mihomo submodule af0c8cd, Go 1.26.3, NDK 29:
//   GOOS=android GOARCH=<abi> CGO_ENABLED=1 \
//   go build -trimpath -buildmode c-shared -tags "foss,with_gvisor,cmfa" \
//     -ldflags "-s -w" cfa/native
val proxyCoreUrl =
    "https://github.com/XtSilan/wrenway-app/releases/download/core-cmfa-2.11.38/wrenway-proxy-core-cmfa-2.11.38.zip"
val proxyCoreSha256 = "35e81a1ab976f5e01a496a4294fd95dffd45b5666eafc37712a152b7f5a46556"
val proxyCoreDir = layout.buildDirectory.dir("generated/proxyCore/jniLibs")
val proxyCoreZipOverride = providers.gradleProperty("proxyCoreZip")

val downloadProxyCore = tasks.register("downloadProxyCore") {
    description = "Downloads and verifies the prebuilt Clash/Mihomo core."
    outputs.dir(proxyCoreDir)
    outputs.upToDateWhen {
        val target = proxyCoreDir.get().asFile
        val marker = File(target, ".sha256")
        marker.isFile && marker.readText().trim() == proxyCoreSha256 &&
            File(target, "arm64-v8a/libclash.so").isFile
    }
    doLast {
        val target = proxyCoreDir.get().asFile
        val marker = File(target, ".sha256")
        if (marker.isFile && marker.readText().trim() == proxyCoreSha256 &&
            File(target, "arm64-v8a/libclash.so").isFile
        ) {
            return@doLast
        }
        target.deleteRecursively()
        target.mkdirs()
        val zip = layout.buildDirectory.file("tmp/wrenway-proxy-core.zip").get().asFile
        zip.parentFile.mkdirs()
        try {
            val override = proxyCoreZipOverride.orNull
            if (override != null) {
                File(override).copyTo(zip, overwrite = true)
            } else {
                URI(proxyCoreUrl).toURL().openStream().use { input ->
                    zip.outputStream().use { output -> input.copyTo(output) }
                }
            }
        } catch (error: Exception) {
            throw GradleException(
                "下载代理内核失败。检查网络，或用 -PproxyCoreZip=/absolute/path/wrenway-proxy-core-cmfa-2.11.38.zip 指定本地包。",
                error,
            )
        }
        val actual = MessageDigest.getInstance("SHA-256")
            .digest(zip.readBytes())
            .joinToString("") { "%02x".format(it) }
        check(actual == proxyCoreSha256) {
            "代理内核校验失败：期望 $proxyCoreSha256，实际 $actual"
        }
        copy {
            from(zipTree(zip))
            into(target)
        }
        marker.writeText(proxyCoreSha256)
    }
}

tasks.matching { it.name == "preBuild" || (it.name.startsWith("merge") && it.name.contains("JniLibFolders")) }
    .configureEach { dependsOn(downloadProxyCore) }

val androidCompileSdkVersion = rootProject.extra["androidCompileSdkVersion"] as Int
val androidCompileSdkVersionMinor = rootProject.extra["androidCompileSdkVersionMinor"] as Int
val androidBuildToolsVersion = rootProject.extra["androidBuildToolsVersion"] as String
val androidMinSdkVersion = rootProject.extra["androidMinSdkVersion"] as Int
val androidSourceCompatibility = rootProject.extra["androidSourceCompatibility"] as JavaVersion
val androidTargetCompatibility = rootProject.extra["androidTargetCompatibility"] as JavaVersion

android {
    namespace = "com.wrenway.proxy"
    compileSdk {
        version = release(androidCompileSdkVersion) {
            minorApiLevel = androidCompileSdkVersionMinor
        }
    }
    buildToolsVersion = androidBuildToolsVersion
    defaultConfig {
        minSdk = androidMinSdkVersion
        consumerProguardFiles("consumer-rules.pro")
    }
    compileOptions {
        sourceCompatibility = androidSourceCompatibility
        targetCompatibility = androidTargetCompatibility
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

androidComponents {
    onVariants { variant ->
        variant.sources.jniLibs?.addStaticSourceDirectory(proxyCoreDir.get().asFile.absolutePath)
    }
}

dependencies {
    implementation(libs.androidx.annotation)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}
