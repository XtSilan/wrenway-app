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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wrenway.core.designsystem.theme.isInDarkTheme
import com.wrenway.core.model.Device
import com.wrenway.core.model.DeviceShare
import com.wrenway.core.model.Subscription

@Composable
fun DeviceDetailLoadingMaterial(innerPadding: PaddingValues) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.detail_loading),
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun DeviceDetailBodyMaterial(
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
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        DeviceOverviewCardMaterial(device)
        if (!device.shared && (shares.isNotEmpty() || (sharesLoading && device.sharing))) {
            Spacer(Modifier.height(18.dp))
            DeviceShareSectionMaterial(
                shares = shares,
                loading = sharesLoading,
                onCreate = onCreateShare,
                onOpen = onOpenShare,
                onShowAll = onShowAllShares,
            )
        }
        Spacer(Modifier.height(18.dp))
        SubscriptionSectionMaterial(
            subscriptions = subscriptions,
            onOpenSubscription = onOpenSubscription,
            onEditSubscription = onEditSubscription,
            onResetSubscription = onResetSubscription,
            onDeleteSubscription = onDeleteSubscription,
        )
        Spacer(Modifier.height(24.dp))
    }
}

private sealed interface ShareCellMaterial {
    data class Person(val share: DeviceShare) : ShareCellMaterial
    data object Plus : ShareCellMaterial
    data object More : ShareCellMaterial
}

@Composable
private fun DeviceShareSectionMaterial(
    shares: List<DeviceShare>,
    loading: Boolean,
    onCreate: () -> Unit,
    onOpen: (DeviceShare) -> Unit,
    onShowAll: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.device_share_section),
                    modifier = Modifier.weight(1f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Spacer(Modifier.height(10.dp))
            if (shares.isEmpty()) {
                if (loading) {
                    Box {
                        ShareSkeletonTiles(base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                        ShareShimmer(Modifier.matchParentSize())
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val cellWidth = 52.dp
                    val gap = 10.dp
                    val columns = ((maxWidth + gap) / (cellWidth + gap)).toInt().coerceAtLeast(3)
                    val capacity = columns * 2
                    val cells: List<ShareCellMaterial> = if (shares.size + 1 <= capacity) {
                        shares.map { ShareCellMaterial.Person(it) } + ShareCellMaterial.Plus
                    } else {
                        shares.take(capacity - 1).map { ShareCellMaterial.Person(it) } +
                            ShareCellMaterial.More
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                        cells.chunked(columns).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                                row.forEach { item ->
                                    ShareCellMaterialView(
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
private fun ShareCellMaterialView(
    item: ShareCellMaterial,
    width: androidx.compose.ui.unit.Dp,
    onOpen: (DeviceShare) -> Unit,
    onCreate: () -> Unit,
    onShowAll: () -> Unit,
) {
    when (item) {
        is ShareCellMaterial.Person -> {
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
                        Text(
                            text = label.take(1).uppercase(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isInDarkTheme()) Color.Black.copy(alpha = 0.78f)
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = label,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        ShareCellMaterial.Plus -> ShareActionTileMaterial(
            symbol = "+",
            label = stringResource(R.string.device_share_link_title),
            width = width,
            onClick = onCreate,
        )

        ShareCellMaterial.More -> ShareActionTileMaterial(
            symbol = "···",
            label = stringResource(R.string.device_share_more),
            width = width,
            onClick = onShowAll,
        )
    }
}

@Composable
private fun ShareActionTileMaterial(
    symbol: String,
    label: String,
    width: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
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
            Text(
                text = symbol,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 9.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DeviceOverviewCardMaterial(device: Device) {
    val capsule = statusCapsule(device.status)
    val statusText = deviceStatusLabel(device.status)
    val context = androidx.compose.ui.platform.LocalContext.current
    val copiedText = stringResource(R.string.copied)
    val icon = rememberDeviceIcon(device)
    val lightPlate = isInDarkTheme() && DeviceIcons.isLinux(device)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .background(
                        if (lightPlate) DeviceIconPlateLight else MaterialTheme.colorScheme.secondaryContainer,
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
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = deviceSecondaryName(device),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(66.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f)),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Update,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.agent_version),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = device.agentVersion.ifBlank { stringResource(R.string.not_reported) },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Notes,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.device_id),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = device.id,
                        modifier = Modifier.weight(1f),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            val clipboard =
                                context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("wrenway", device.id))
                            Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(24.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.copy),
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UsageCardMaterial(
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.usage_title),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.weight(1f))
                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { rangeMenu = true }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = rangeLabel,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    if (rangeMenu) {
                        ModalBottomSheet(onDismissRequest = { rangeMenu = false }) {
                            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                                UsageRange.entries.forEach { option ->
                                    ListItem(
                                        headlineContent = {
                                            Text(
                                                stringResource(
                                                    when (option) {
                                                        UsageRange.DAY -> R.string.usage_24h
                                                        UsageRange.WEEK -> R.string.usage_7d
                                                        UsageRange.MONTH -> R.string.usage_30d
                                                    },
                                                ),
                                            )
                                        },
                                        modifier = Modifier.clickable {
                                            rangeMenu = false
                                            onRangeChange(option)
                                        },
                                    )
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
                    UsageStatMaterial(
                        icon = Icons.Rounded.Download,
                        tint = UsageDownloadColor,
                        value = formatBytes(downloadBytes),
                        label = stringResource(R.string.usage_download),
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    UsageStatMaterial(
                        icon = Icons.Rounded.Upload,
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
                    gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable(onClick = onRetry),
                )
            } else if (traffic.loading && history == null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.detail_loading),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun UsageStatMaterial(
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
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                fontSize = 9.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SubscriptionSectionMaterial(
    subscriptions: List<Subscription>,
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
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.subscriptions_count, subscriptions.size),
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(10.dp))
    if (subscriptions.isEmpty()) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.no_subscriptions),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    } else {
        subscriptions.forEach { subscription ->
            SubscriptionCardMaterial(
                subscription = subscription,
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
private fun SubscriptionCardMaterial(
    subscription: Subscription,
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

    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (disabled) 0.6f else 1f)
    val fillColor = when (tone) {
        UsageTone.NORMAL -> MaterialTheme.colorScheme.primary
        UsageTone.WARNING -> UsageWarningColor
        UsageTone.ALERT -> UsageAlertColor
        UsageTone.DISABLED -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        UsageTone.NONE -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = contentAlpha),
                        RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha),
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subscription.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    maxLines = 1,
                )
                Spacer(Modifier.height(8.dp))
                if (progress != null) {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth(),
                        color = fillColor,
                        trackColor = trackColor,
                    )
                } else if (unlimited && !disabled) {
                    UnlimitedTrafficBar(
                        modifier = Modifier.fillMaxWidth(),
                        height = 4.dp,
                    )
                } else {
                    androidx.compose.material3.LinearProgressIndicator(
                        progress = { 0f },
                        modifier = Modifier.fillMaxWidth(),
                        color = trackColor,
                        trackColor = trackColor,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.more_actions),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.edit_subscription)) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.reset_subscription)) },
                        onClick = {
                            menuExpanded = false
                            onReset()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete_subscription)) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                        colors = MenuDefaults.itemColors(
                            textColor = MaterialTheme.colorScheme.error,
                        ),
                    )
                }
            }
        }
    }
}
