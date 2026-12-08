package com.wrenway.feature.devices

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wrenway.core.designsystem.component.miuix.DropdownItem
import com.wrenway.core.designsystem.theme.isInDarkTheme
import com.wrenway.core.model.Device
import com.wrenway.core.model.DeviceShare
import com.wrenway.core.model.Subscription
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.icon.extended.Download
import top.yukonga.miuix.kmp.icon.extended.ExpandMore
import top.yukonga.miuix.kmp.icon.extended.Layers
import top.yukonga.miuix.kmp.icon.extended.Notes
import top.yukonga.miuix.kmp.icon.extended.Tune
import top.yukonga.miuix.kmp.icon.extended.Update
import top.yukonga.miuix.kmp.icon.extended.UploadCloud
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowListPopup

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
    traffic: DeviceTrafficState,
    onRangeChange: (UsageRange) -> Unit,
    onRetryTraffic: () -> Unit,
    onOpenSubscription: (Subscription) -> Unit,
    onEditSubscription: (Subscription) -> Unit,
    onResetSubscription: (Subscription) -> Unit,
    onDeleteSubscription: (Subscription) -> Unit,
    shares: List<DeviceShare>,
    sharesLoading: Boolean,
    onCreateShare: () -> Unit,
    onOpenShare: (DeviceShare) -> Unit,
    onShowAllShares: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        DeviceOverviewCardMiuix(device)
        if (!device.shared && (shares.isNotEmpty() || (sharesLoading && device.sharing))) {
            Spacer(Modifier.height(18.dp))
            DeviceShareSectionMiuix(
                shares = shares,
                loading = sharesLoading,
                onCreate = onCreateShare,
                onOpen = onOpenShare,
                onShowAll = onShowAllShares,
            )
        }
        Spacer(Modifier.height(18.dp))
        SubscriptionSectionMiuix(
            subscriptions = subscriptions,
            allowManage = !device.shared,
            onOpenSubscription = onOpenSubscription,
            onEditSubscription = onEditSubscription,
            onResetSubscription = onResetSubscription,
            onDeleteSubscription = onDeleteSubscription,
        )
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
    val lightPlate = isInDarkTheme() && DeviceIcons.isLinux(device)

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(
                        if (lightPlate) DeviceIconPlateLight else colorScheme.secondaryContainer,
                        RoundedCornerShape(18.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                DeviceIcon(
                    bitmap = icon,
                    tint = null,
                    modifier = Modifier.size(34.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1.15f)) {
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
                Spacer(Modifier.height(7.dp))
                Text(
                    text = devicePrimaryName(device),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = deviceSecondaryName(device),
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(66.dp)
                    .background(colorScheme.onSurfaceVariantSummary.copy(alpha = 0.15f)),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = MiuixIcons.Update,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.agent_version),
                        fontSize = 10.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = device.agentVersion.ifBlank { stringResource(R.string.not_reported) },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = MiuixIcons.Notes,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.device_id),
                        fontSize = 10.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = device.id,
                        modifier = Modifier.weight(1f),
                        fontSize = 11.sp,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = MiuixIcons.Copy,
                        contentDescription = stringResource(R.string.copy),
                        tint = colorScheme.primary,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable { copyText(context, device.id, copiedText) },
                    )
                }
            }
        }
    }
}

@Composable
private fun UsageCardMiuix(
    traffic: DeviceTrafficState,
    subscriptions: List<Subscription>,
    onRangeChange: (UsageRange) -> Unit,
    onRetry: () -> Unit,
) {
    val range = traffic.range
    var rangeMenu by remember { mutableStateOf(false) }
    val history = traffic.history
    val points = history?.points.orEmpty()
    val downloadBytes = if (history != null) {
        history.totalDownloadBytes
    } else {
        subscriptions.sumOf { it.traffic.downloadBytes }
    }
    val uploadBytes = if (history != null) {
        history.totalUploadBytes
    } else {
        subscriptions.sumOf { it.traffic.uploadBytes }
    }
    val rangeLabel = stringResource(
        when (range) {
            UsageRange.DAY -> R.string.usage_24h
            UsageRange.WEEK -> R.string.usage_7d
            UsageRange.MONTH -> R.string.usage_30d
        },
    )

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
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                )
                Spacer(Modifier.weight(1f))
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colorScheme.secondaryContainer.copy(alpha = 0.6f))
                            .clickable { rangeMenu = true }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = rangeLabel,
                            fontSize = 10.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = MiuixIcons.ExpandMore,
                            contentDescription = null,
                            tint = colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    WindowListPopup(
                        show = rangeMenu,
                        onDismissRequest = { rangeMenu = false },
                        enableWindowDim = true,
                    ) {
                        ListPopupColumn {
                            UsageRange.entries.forEachIndexed { index, option ->
                                DropdownItem(
                                    text = stringResource(
                                        when (option) {
                                            UsageRange.DAY -> R.string.usage_24h
                                            UsageRange.WEEK -> R.string.usage_7d
                                            UsageRange.MONTH -> R.string.usage_30d
                                        },
                                    ),
                                    optionSize = UsageRange.entries.size,
                                    index = index,
                                ) {
                                    rangeMenu = false
                                    onRangeChange(option)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(modifier = Modifier.weight(1.15f)) {
                    UsageStatMiuix(
                        icon = MiuixIcons.Download,
                        tint = UsageDownloadColor,
                        value = formatBytes(downloadBytes),
                        label = stringResource(R.string.usage_download),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    UsageStatMiuix(
                        icon = MiuixIcons.UploadCloud,
                        tint = UsageUploadColor,
                        value = formatBytes(uploadBytes),
                        label = stringResource(R.string.usage_upload),
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.width(10.dp))
                UsageAreaChart(
                    points = points,
                    range = range,
                    uploadColor = UsageUploadColor,
                    downloadColor = UsageDownloadColor,
                    gridColor = colorScheme.onSurface.copy(alpha = 0.10f),
                    labelColor = colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier
                        .weight(1f)
                        .height(104.dp),
                )
            }
            if (traffic.error != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.usage_load_failed),
                    fontSize = 10.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.clickable(onClick = onRetry),
                )
            } else if (traffic.loading && history == null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.detail_loading),
                    fontSize = 10.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun UsageStatMiuix(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .background(tint.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp),
            )
        }
        Spacer(Modifier.width(6.dp))
        Column {
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                fontSize = 9.sp,
                color = colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }
    }
}

private sealed interface ShareCell {
    data class Person(val share: DeviceShare) : ShareCell
    data object Plus : ShareCell
    data object More : ShareCell
}

@Composable
private fun DeviceShareSectionMiuix(
    shares: List<DeviceShare>,
    loading: Boolean,
    onCreate: () -> Unit,
    onOpen: (DeviceShare) -> Unit,
    onShowAll: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.device_share_section),
                    modifier = Modifier.weight(1f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(10.dp))
            if (shares.isEmpty()) {
                if (loading) {
                    Box {
                        ShareSkeletonTiles(base = colorScheme.onSurface.copy(alpha = 0.12f))
                        ShareShimmer(Modifier.matchParentSize())
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val cellWidth = 52.dp
                    val gap = 10.dp
                    val columns = ((maxWidth + gap) / (cellWidth + gap)).toInt().coerceAtLeast(3)
                    val capacity = columns * 2
                    val cells: List<ShareCell> = if (shares.size + 1 <= capacity) {
                        shares.map { ShareCell.Person(it) } + ShareCell.Plus
                    } else {
                        shares.take(capacity - 1).map { ShareCell.Person(it) } + ShareCell.More
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        cells.chunked(columns).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                row.forEach { item ->
                                    ShareCellView(
                                        item = item,
                                        width = cellWidth,
                                        onOpen = onOpen,
                                        onCreate = onCreate,
                                        onShowAll = onShowAll,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareCellView(
    item: ShareCell,
    width: Dp,
    onOpen: (DeviceShare) -> Unit,
    onCreate: () -> Unit,
    onShowAll: () -> Unit,
) {
    when (item) {
        is ShareCell.Person -> {
            val share = item.share
            val pending = share.isPending
            val label = when {
                pending -> stringResource(R.string.device_share_pending)
                share.isDisabled -> stringResource(R.string.device_share_disabled)
                else -> share.recipientName.ifBlank { share.recipientEmail.substringBefore('@') }
                    .ifBlank { stringResource(R.string.device_share_pending) }
            }
            Column(
                modifier = Modifier.width(width).clickable { onOpen(share) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(shareAvatarColor(), CircleShape)
                        .border(1.dp, shareAvatarBorderColor(), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (pending) {
                        Image(
                            painter = painterResource(R.drawable.ic_share_pending_user),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(Color(0xFF444343)),
                            modifier = Modifier.size(24.dp),
                        )
                    } else {
                        MiuixShareText(
                            text = label.take(1).uppercase(),
                            color = if (isInDarkTheme()) Color.Black.copy(alpha = 0.78f)
                            else colorScheme.onSurface,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = label,
                    fontSize = 9.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        ShareCell.Plus -> ShareActionTile(
            symbol = "+",
            label = stringResource(R.string.device_share_link_title),
            width = width,
            onClick = onCreate,
        )

        ShareCell.More -> ShareActionTile(
            symbol = "···",
            label = stringResource(R.string.device_share_more),
            width = width,
            onClick = onShowAll,
        )
    }
}

@Composable
private fun ShareActionTile(symbol: String, label: String, width: Dp, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(width).clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(shareActionColor(), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            MiuixShareText(text = symbol, color = colorScheme.onSurfaceVariantSummary)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 9.sp,
            color = colorScheme.onSurfaceVariantSummary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MiuixShareText(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(
        text = text,
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        color = color,
        maxLines = 1,
    )
}

@Composable
private fun SubscriptionSectionMiuix(
    subscriptions: List<Subscription>,
    allowManage: Boolean,
    onOpenSubscription: (Subscription) -> Unit,
    onEditSubscription: (Subscription) -> Unit,
    onResetSubscription: (Subscription) -> Unit,
    onDeleteSubscription: (Subscription) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.subscriptions_manage),
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurface,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.subscriptions_count, subscriptions.size),
            fontSize = 11.sp,
            color = colorScheme.onSurfaceVariantSummary,
        )
    }
    Spacer(Modifier.height(10.dp))
    if (subscriptions.isEmpty()) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.no_subscriptions),
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    } else {
        subscriptions.forEach { subscription ->
            SubscriptionCardMiuix(
                subscription = subscription,
                allowManage = allowManage,
                onClick = { onOpenSubscription(subscription) },
                onEdit = { onEditSubscription(subscription) },
                onReset = { onResetSubscription(subscription) },
                onDelete = { onDeleteSubscription(subscription) },
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun SubscriptionCardMiuix(
    subscription: Subscription,
    allowManage: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val tone = subscriptionTone(subscription)
    val disabled = tone == UsageTone.DISABLED
    val contentAlpha = if (disabled) 0.5f else 1f
    val progress = subscriptionProgress(subscription)
    val unlimited = subscription.hasTraffic && (subscription.traffic.limitBytes ?: 0L) <= 0L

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
                    .size(44.dp)
                    .background(
                        colorScheme.secondaryContainer.copy(alpha = contentAlpha),
                        RoundedCornerShape(12.dp),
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
                    maxLines = 1,
                )
                Spacer(Modifier.height(8.dp))
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = progress,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ProgressIndicatorDefaults.progressIndicatorColors(
                            foregroundColor = fillColor,
                            backgroundColor = trackColor,
                        ),
                        height = 4.dp,
                    )
                } else if (unlimited && !disabled) {
                    // Unlimited quota: a scrolling rainbow line, never a fake percentage.
                    UnlimitedTrafficBar(
                        modifier = Modifier.fillMaxWidth(),
                        height = 4.dp,
                    )
                } else {
                    // No data: placeholder track only.
                    LinearProgressIndicator(
                        progress = 0f,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ProgressIndicatorDefaults.progressIndicatorColors(
                            foregroundColor = trackColor,
                            backgroundColor = trackColor,
                        ),
                        height = 4.dp,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            if (allowManage) Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.more_actions),
                        tint = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                WindowListPopup(
                    show = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    enableWindowDim = true,
                ) {
                    ListPopupColumn {
                        DropdownItem(
                            text = stringResource(R.string.edit_subscription),
                            optionSize = 3,
                            index = 0,
                        ) {
                            menuExpanded = false
                            onEdit()
                        }
                        DropdownItem(
                            text = stringResource(R.string.reset_subscription),
                            optionSize = 3,
                            index = 1,
                        ) {
                            menuExpanded = false
                            onReset()
                        }
                        DropdownItem(
                            text = stringResource(R.string.delete_subscription),
                            optionSize = 3,
                            index = 2,
                            contentColor = colorScheme.error,
                        ) {
                            menuExpanded = false
                            onDelete()
                        }
                    }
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
