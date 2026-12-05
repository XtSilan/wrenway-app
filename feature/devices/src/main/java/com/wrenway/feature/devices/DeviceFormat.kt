package com.wrenway.feature.devices

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.wrenway.core.model.SubscriptionStatus
import java.util.Locale

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val gb = bytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    val kb = bytes.toDouble() / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
        else -> "$bytes B"
    }
}

fun formatLimit(limitBytes: Long?): String =
    if (limitBytes == null || limitBytes <= 0L) "∞" else formatBytes(limitBytes)

fun subscriptionStatusLabel(status: SubscriptionStatus): Int = when (status) {
    SubscriptionStatus.ACTIVE -> R.string.subscription_active
    SubscriptionStatus.EXHAUSTED -> R.string.subscription_exhausted
    SubscriptionStatus.SUSPENDED -> R.string.subscription_suspended
    SubscriptionStatus.PAUSED -> R.string.subscription_paused
    SubscriptionStatus.EXPIRED -> R.string.subscription_expired
}

fun qrBitmap(text: String, size: Int): Bitmap? = runCatching {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    for (x in 0 until size) {
        for (y in 0 until size) {
            bitmap.setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
        }
    }
    bitmap
}.getOrNull()
