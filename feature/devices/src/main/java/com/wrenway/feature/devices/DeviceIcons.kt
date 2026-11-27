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

    fun assetFor(device: Device): String {
        val hint = "${device.kind} ${device.hostname} ${device.agentName}".lowercase()
        return if (hint.contains("linux")) "device-icons/linux.svg" else "device-icons/windows.svg"
    }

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
