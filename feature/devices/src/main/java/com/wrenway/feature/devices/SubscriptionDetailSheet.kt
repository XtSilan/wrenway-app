package com.wrenway.feature.devices

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.core.model.Subscription
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.icon.extended.Link
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionDetailSheet(
    subscription: Subscription,
    onDismiss: () -> Unit,
) {
    when (LocalUiMode.current) {
        UiMode.Miuix -> WindowBottomSheet(
            show = true,
            title = subscription.name,
            onDismissRequest = onDismiss,
        ) {
            SubscriptionDetailMiuix(subscription)
        }

        UiMode.Material -> {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
                SubscriptionDetailMaterial(subscription, onDismiss)
            }
        }
    }
}

@Composable
private fun SubscriptionDetailMiuix(subscription: Subscription) {
    val context = LocalContext.current
    val url = subscription.subscriptionUrl
    val qr = remember(url) { if (url.isBlank()) null else qrBitmap(url, 560) }
    val copiedText = stringResource(R.string.link_copied)
    val tone = subscriptionTone(subscription)
    val progress = subscriptionProgress(subscription)
    val hasLimit = subscription.hasTraffic && subscription.traffic.limitBytes != null

    val trackColor = colorScheme.secondaryContainer
    val fillColor = when (tone) {
        UsageTone.NORMAL -> colorScheme.primary
        UsageTone.WARNING -> UsageWarningColor
        UsageTone.ALERT -> UsageAlertColor
        UsageTone.DISABLED -> colorScheme.onSurfaceVariantSummary.copy(alpha = 0.4f)
        UsageTone.NONE -> colorScheme.primary.copy(alpha = 0.25f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        MiuixText(
                            text = stringResource(R.string.used_traffic),
                            fontSize = 11.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(2.dp))
                        MiuixText(
                            text = if (subscription.hasTraffic) {
                                formatBytes(subscription.traffic.usedBytes)
                            } else {
                                stringResource(R.string.no_traffic_data)
                            },
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        MiuixText(
                            text = stringResource(R.string.total_traffic),
                            fontSize = 11.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(2.dp))
                        MiuixText(
                            text = if (subscription.hasTraffic) {
                                formatLimit(subscription.traffic.limitBytes)
                            } else {
                                "—"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurface,
                        )
                    }
                }
                if (subscription.hasTraffic) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = {
                            when {
                                progress != null -> progress
                                hasLimit -> 0f
                                else -> 1f
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ProgressIndicatorDefaults.progressIndicatorColors(
                            foregroundColor = if (progress != null || hasLimit) fillColor else fillColor.copy(alpha = 0.25f),
                            backgroundColor = trackColor,
                        ),
                        height = 4.dp,
                    )
                }
                Spacer(Modifier.height(10.dp))
                MiuixText(
                    text = "${subscription.boundDevice} · ${subscription.deviceName}",
                    fontSize = 10.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        QrBlock(
            hasQr = qr != null,
            qr = qr,
            emptyLabel = stringResource(R.string.no_subscription_url),
            emptyColor = colorScheme.onSurfaceVariantSummary,
        )
        Spacer(Modifier.height(10.dp))
        if (url.isNotBlank()) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = MiuixIcons.Link,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    MiuixText(
                        text = url,
                        modifier = Modifier.weight(1f),
                        fontSize = 10.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = MiuixIcons.Copy,
                        contentDescription = stringResource(R.string.copy_link),
                        tint = colorScheme.primary,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { copyLink(context, url, copiedText) },
                    )
                    Spacer(Modifier.width(4.dp))
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { if (url.isNotBlank()) copyLink(context, url, copiedText) },
                modifier = Modifier.weight(1f),
                enabled = url.isNotBlank(),
            ) {
                MiuixText(stringResource(R.string.copy_link))
            }
            Button(
                onClick = { if (url.isNotBlank()) openClash(context, subscription) },
                modifier = Modifier.weight(1f),
                enabled = url.isNotBlank(),
                colors = ButtonDefaults.buttonColorsPrimary(),
            ) {
                MiuixText(stringResource(R.string.open_in_clash))
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SubscriptionDetailMaterial(subscription: Subscription, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val url = subscription.subscriptionUrl
    val qr = remember(url) { if (url.isBlank()) null else qrBitmap(url, 560) }
    val copiedText = stringResource(R.string.link_copied)
    val tone = subscriptionTone(subscription)
    val progress = subscriptionProgress(subscription)
    val hasLimit = subscription.hasTraffic && subscription.traffic.limitBytes != null

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val fillColor = when (tone) {
        UsageTone.NORMAL -> MaterialTheme.colorScheme.primary
        UsageTone.WARNING -> UsageWarningColor
        UsageTone.ALERT -> UsageAlertColor
        UsageTone.DISABLED -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        UsageTone.NONE -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Text(
            text = subscription.name,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(12.dp))
        androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.used_traffic),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (subscription.hasTraffic) {
                                formatBytes(subscription.traffic.usedBytes)
                            } else {
                                stringResource(R.string.no_traffic_data)
                            },
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.total_traffic),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (subscription.hasTraffic) {
                                formatLimit(subscription.traffic.limitBytes)
                            } else {
                                "—"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                if (subscription.hasTraffic) {
                    Spacer(Modifier.height(10.dp))
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = {
                            when {
                                progress != null -> progress
                                hasLimit -> 0f
                                else -> 1f
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        color = if (progress != null || hasLimit) fillColor else fillColor.copy(alpha = 0.25f),
                        trackColor = trackColor,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${subscription.boundDevice} · ${subscription.deviceName}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        QrBlock(
            hasQr = qr != null,
            qr = qr,
            emptyLabel = stringResource(R.string.no_subscription_url),
            emptyColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        if (url.isNotBlank()) {
            androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = url,
                        modifier = Modifier.weight(1f),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            androidx.compose.material3.OutlinedButton(
                onClick = { if (url.isNotBlank()) copyLink(context, url, copiedText) },
                modifier = Modifier.weight(1f),
                enabled = url.isNotBlank(),
            ) {
                Text(stringResource(R.string.copy_link))
            }
            androidx.compose.material3.Button(
                onClick = { if (url.isNotBlank()) openClash(context, subscription) },
                modifier = Modifier.weight(1f),
                enabled = url.isNotBlank(),
            ) {
                Text(stringResource(R.string.open_in_clash))
            }
        }
        Spacer(Modifier.height(12.dp))
        androidx.compose.material3.TextButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.done))
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun QrBlock(
    hasQr: Boolean,
    qr: android.graphics.Bitmap?,
    emptyLabel: String,
    emptyColor: Color,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (hasQr && qr != null) {
            Image(
                bitmap = qr.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.size(200.dp),
            )
        } else {
            androidx.compose.material3.Text(
                text = emptyLabel,
                fontSize = 12.sp,
                color = emptyColor,
            )
        }
    }
}

private fun copyLink(context: Context, url: String, toast: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("subscription", url))
    Toast.makeText(context, toast, Toast.LENGTH_SHORT).show()
}

private fun openClash(context: Context, subscription: Subscription) {
    val url = subscription.subscriptionUrl
    if (url.isBlank()) {
        Toast.makeText(context, R.string.no_subscription_url, Toast.LENGTH_SHORT).show()
        return
    }
    val deepLink = Uri.parse(
        "clash://install-config?url=${Uri.encode(url)}&name=${Uri.encode(subscription.name)}",
    )
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, deepLink).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (_: Exception) {
        Toast.makeText(context, R.string.clash_not_installed, Toast.LENGTH_SHORT).show()
    }
}
