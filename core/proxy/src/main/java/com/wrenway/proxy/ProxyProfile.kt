package com.wrenway.proxy

import android.content.Context
import java.io.File

object ProxyProfile {
    private const val BUNDLED_PROFILE = "wrenway/config.yaml"

    fun profileDir(context: Context): File =
        File(context.filesDir, "proxy/profile").apply { mkdirs() }

    fun ensureProfile(context: Context): File {
        val dir = profileDir(context)
        val config = File(dir, "config.yaml")
        if (!config.exists()) {
            context.assets.open(BUNDLED_PROFILE).use { input ->
                config.outputStream().use { input.copyTo(it) }
            }
        }
        return dir
    }

    fun writeProfile(context: Context, yaml: String): File {
        val dir = profileDir(context)
        File(dir, "config.yaml").writeText(yaml)
        return dir
    }
}
