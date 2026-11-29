package com.wrenway.feature.devices

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import com.caverock.androidsvg.SVG
import com.wrenway.core.model.Device

/**
 * Renders the original Windows/Linux SVG artwork with AndroidSVG. Rendering once into a
 * small bitmap keeps the 1700-path Linux logo cheap while the grid recomposes.
 */
object DeviceIcons {
    private val cache = mutableMapOf<String, Bitmap>()

    private val LINUX_HINTS = listOf(
        "linux", "ubuntu", "debian", "centos", "fedora", "arch", "opensuse",
        "alpine", "raspbian", "raspberry", "openwrt", "istoreos", "wsl", "vm",
        "server", "nas", "docker", "kali", "gentoo", "mint",
    )
    private val WINDOWS_HINTS = listOf("windows", "win", "desktop", "laptop", "msi", "pc")

    fun isLinux(device: Device): Boolean {
        val platform = device.platform.trim().lowercase()
        if (platform.isNotBlank()) {
            return platform == "linux" || platform.startsWith("linux-") ||
                platform.contains("ubuntu") || platform.contains("debian")
        }
        val hint = "${device.kind} ${device.hostname} ${device.agentName}".lowercase()
        if (LINUX_HINTS.any { hint.contains(it) }) return true
        if (WINDOWS_HINTS.any { hint.contains(it) }) return false
        // No hint: agents default to Windows unless the kind field says otherwise.
        return false
    }

    fun assetFor(device: Device): String =
        if (isLinux(device)) "device-icons/linux.svg" else "device-icons/windows.svg"

    fun load(context: Context, asset: String, sizePx: Int): Bitmap? {
        val key = "$asset@$sizePx"
        cache[key]?.let { return it }
        return runCatching {
            val svg = context.assets.open(asset).use { SVG.getFromInputStream(it) }
            svg.setDocumentWidth(sizePx.toFloat())
            svg.setDocumentHeight(sizePx.toFloat())
            val picture = svg.renderToPicture()
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            Canvas(bitmap).drawPicture(picture)
            cache[key] = bitmap
            bitmap
        }.getOrNull()
    }
}
