package com.wrenway.feature.devices

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wrenway.core.model.Device
import com.wrenway.core.model.Subscription
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.icon.extended.Download
import top.yukonga.miuix.kmp.icon.extended.Layers
import top.yukonga.miuix.kmp.icon.extended.Tune
import top.yukonga.miuix.kmp.icon.extended.UploadCloud
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

enum class UsageRange { DAY, WEEK, MONTH }

@Composable
fun DeviceDetailLoadingMiuix(innerPadding: PaddingValues) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        InfiniteProgressIndicator()
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.detail_loading),
            fontSize = 13.sp,
            color = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
fun DeviceDetailBodyMiuix(
    device: Device,
    subscriptions: List<Subscription>,
    onOpenSubscription: (Subscription) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        DeviceOverviewCardMiuix(device)
        Spacer(Modifier.height(12.dp))
        UsageCardMiuix()
        Spacer(Modifier.height(12.dp))
        SubscriptionSectionMiuix(subscriptions, onOpenSubscription)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DeviceOverviewCardMiuix(device: Device) {
    val capsule = statusCapsule(device.status)
    val statusText = deviceStatusLabel(device.status)
    val context = LocalContext.current
    val copiedText = stringResource(R.string.copied)
    val icon = rememberDeviceIcon(device)
    val linuxIcon = DeviceIcons.isLinux(device)
    val iconTint = if (com.wrenway.core.designsystem.theme.isInDarkTheme() && linuxIcon) {
        colorScheme.onSurface
    } else {
        null
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .background(capsule.backgroundColor, RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(capsule.dotColor, CircleShape),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = statusText,
                        fontSize = 10.sp,
                        color = capsule.textColor,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (device.agentVersion.isNotBlank()) {
                    Text(
                        text = "v${device.agentVersion}",
                        fontSize = 11.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(
                            colorScheme.secondaryContainer,
                            RoundedCornerShape(12.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    DeviceIcon(
                        bitmap = icon,
                        tint = iconTint,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = device.hostname.ifBlank { device.name },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = device.agentName.ifBlank { stringResource(R.string.not_reported) },
                        fontSize = 12.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.device_id),
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = device.id,
                    modifier = Modifier.weight(1f),
                    fontSize = 11.sp,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(
                    text = stringResource(R.string.copy),
                    onClick = { copyText(context, device.id, copiedText) },
                )
            }
        }
    }
}

@Composable
private fun UsageCardMiuix() {
    var range by remember { mutableStateOf(UsageRange.DAY) }
    // Traffic trend API is not available yet; render zeros so the layout stays stable.
    val chartPoints = remember { List(24) { 0f } }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = MiuixIcons.Tune,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.usage_title),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                )
                Spacer(Modifier.weight(1f))
                UsageRange.values().forEach { option ->
                    if (option != UsageRange.DAY) Spacer(Modifier.width(2.dp))
                    val label = stringResource(
                        when (option) {
                            UsageRange.DAY -> R.string.usage_24h
                            UsageRange.WEEK -> R.string.usage_7d
                            UsageRange.MONTH -> R.string.usage_30d
                        },
                    )
                    TextButton(
                        text = label,
                        onClick = { range = option },
                        colors = if (range == option) {
                            top.yukonga.miuix.kmp.basic.ButtonDefaults.textButtonColorsPrimary()
                        } else {
                            top.yukonga.miuix.kmp.basic.ButtonDefaults.textButtonColors()
                        },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = MiuixIcons.Download,
                            contentDescription = null,
                            tint = UsageDownloadColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.usage_download),
                            fontSize = 11.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "0 MB",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = MiuixIcons.UploadCloud,
                            contentDescription = null,
                            tint = UsageUploadColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.usage_upload),
                            fontSize = 11.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "0 MB",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            UsageAreaChart(
                points = chartPoints,
                lineColor = colorScheme.primary.copy(alpha = 0.55f),
                fillColor = colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp),
            )
        }
    }
}

@Composable
private fun SubscriptionSectionMiuix(
    subscriptions: List<Subscription>,
    onOpenSubscription: (Subscription) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = MiuixIcons.Layers,
            contentDescription = null,
            tint = colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.subscriptions_manage),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurface,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = stringResource(R.string.subscriptions_count, subscriptions.size),
            fontSize = 11.sp,
            color = colorScheme.onSurfaceVariantSummary,
        )
    }
    Spacer(Modifier.height(8.dp))
    subscriptions.forEach { subscription ->
        Spacer(Modifier.height(8.dp))
        SubscriptionCardMiuix(subscription, onClick = { onOpenSubscription(subscription) })
    }
}

@Composable
private fun SubscriptionCardMiuix(subscription: Subscription, onClick: () -> Unit) {
    val tone = subscriptionTone(subscription)
    val disabled = tone == UsageTone.DISABLED
    val contentAlpha = if (disabled) 0.5f else 1f
    val progress = subscriptionProgress(subscription)
    val hasLimit = subscription.hasTraffic && subscription.traffic.limitBytes != null

    val trackColor = colorScheme.secondaryContainer.copy(alpha = if (disabled) 0.6f else 1f)
    val fillColor = when (tone) {
        UsageTone.NORMAL -> colorScheme.primary
        UsageTone.WARNING -> UsageWarningColor
        UsageTone.ALERT -> UsageAlertColor
        UsageTone.DISABLED -> colorScheme.onSurfaceVariantSummary.copy(alpha = 0.4f)
        UsageTone.NONE -> colorScheme.primary.copy(alpha = 0.25f)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        colorScheme.secondaryContainer.copy(alpha = contentAlpha),
                        RoundedCornerShape(10.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MiuixIcons.Layers,
                    contentDescription = null,
                    tint = colorScheme.primary.copy(alpha = contentAlpha),
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subscription.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface.copy(alpha = contentAlpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (subscription.hasTraffic) {
                        "${formatBytes(subscription.traffic.usedBytes)} / " +
                            formatLimit(subscription.traffic.limitBytes)
                    } else {
                        stringResource(R.string.no_traffic_data)
                    },
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariantSummary.copy(alpha = contentAlpha),
                )
                Spacer(Modifier.height(8.dp))
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ProgressIndicatorDefaults.progressIndicatorColors(
                            foregroundColor = fillColor,
                            backgroundColor = trackColor,
                        ),
                        height = 4.dp,
                    )
                } else if (subscription.hasTraffic && !hasLimit) {
                    // Unlimited quota: a low-saturation decorative line, never a fake percent.
                    LinearProgressIndicator(
                        progress = { 1f },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ProgressIndicatorDefaults.progressIndicatorColors(
                            foregroundColor = fillColor,
                            backgroundColor = trackColor,
                        ),
                        height = 4.dp,
                    )
                } else {
                    // No data: placeholder track only.
                    LinearProgressIndicator(
                        progress = { 0f },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ProgressIndicatorDefaults.progressIndicatorColors(
                            foregroundColor = trackColor,
                            backgroundColor = trackColor,
                        ),
                        height = 4.dp,
                    )
                }
            }
        }
    }
}

private fun copyText(context: Context, text: String, toast: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("wrenway", text))
    Toast.makeText(context, toast, Toast.LENGTH_SHORT).show()
}
