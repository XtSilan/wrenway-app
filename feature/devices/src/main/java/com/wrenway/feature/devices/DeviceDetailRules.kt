package com.wrenway.feature.devices

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.wrenway.core.model.Device
import com.wrenway.core.model.DeviceStatus
import com.wrenway.core.model.Subscription
import com.wrenway.core.model.SubscriptionStatus

/**
 * Shared visual rules for the device detail page.
 */

data class StatusCapsule(
    val dotColor: Color,
    val textColor: Color,
    val backgroundColor: Color,
)

@Composable
fun statusCapsule(status: DeviceStatus): StatusCapsule {
    return when (status) {
        DeviceStatus.ONLINE -> StatusCapsule(
            dotColor = Color(0xFF22C55E),
            textColor = Color(0xFF16A34A),
            backgroundColor = Color(0xFF22C55E).copy(alpha = 0.12f),
        )

        DeviceStatus.OFFLINE -> StatusCapsule(
            dotColor = Color(0xFF9CA3AF),
            textColor = Color(0xFF6B7280),
            backgroundColor = Color(0xFF9CA3AF).copy(alpha = 0.14f),
        )

        DeviceStatus.ERROR -> StatusCapsule(
            dotColor = Color(0xFFEF4444),
            textColor = Color(0xFFDC2626),
            backgroundColor = Color(0xFFEF4444).copy(alpha = 0.10f),
        )

        DeviceStatus.CONNECTING -> StatusCapsule(
            dotColor = Color(0xFFF59E0B),
            textColor = Color(0xFFD97706),
            backgroundColor = Color(0xFFF59E0B).copy(alpha = 0.12f),
        )
    }
}

/**
 * Progress bar rules:
 * - Limited plan: real used/limit percentage. >=80% orange warning, >=95% red alert.
 * - Unlimited plan: no fake percentage; a low-saturation decorative line instead.
 * - Disabled subscription: neutral gray regardless of quota.
 * - No traffic data: placeholder track, no invented numbers.
 */
enum class UsageTone { NORMAL, WARNING, ALERT, DISABLED, NONE }

fun subscriptionTone(subscription: Subscription): UsageTone {
    if (subscription.status != SubscriptionStatus.ACTIVE) return UsageTone.DISABLED
    if (!subscription.hasTraffic) return UsageTone.NONE
    val limit = subscription.traffic.limitBytes ?: return UsageTone.NONE
    if (limit <= 0) return UsageTone.NONE
    val ratio = subscription.traffic.usedBytes.toFloat() / limit.toFloat()
    return when {
        ratio >= 0.95f -> UsageTone.ALERT
        ratio >= 0.80f -> UsageTone.WARNING
        else -> UsageTone.NORMAL
    }
}

fun subscriptionProgress(subscription: Subscription): Float? {
    if (!subscription.hasTraffic) return null
    val limit = subscription.traffic.limitBytes ?: return null
    if (limit <= 0) return null
    return (subscription.traffic.usedBytes.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
}

val UsageWarningColor = Color(0xFFF59E0B)
val UsageAlertColor = Color(0xFFEF4444)
val UsageDownloadColor = Color(0xFF3B82F6)
val UsageUploadColor = Color(0xFF22C55E)

/** The detail title prefers the live agent name once loaded, else the route hint. */
fun detailTitle(device: Device?, fallback: String): String =
    device?.agentName?.takeIf { it.isNotBlank() } ?: fallback
