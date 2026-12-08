package com.wrenway.feature.devices

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button as MaterialButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import com.wrenway.core.designsystem.theme.isInDarkTheme
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.core.model.DeviceShare
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceShareDetailSheet(
    share: DeviceShare,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    onToggleStatus: (String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val pending = share.isPending
    val title = when {
        pending -> stringResource(R.string.device_share_pending)
        share.isDisabled -> stringResource(R.string.device_share_disabled)
        else -> share.recipientEmail.ifBlank { share.recipientName }
    }
    when (LocalUiMode.current) {
        UiMode.Miuix -> WindowBottomSheet(
            show = true,
            title = title,
            onDismissRequest = onDismiss,
            insideMargin = DpSize(20.dp, 20.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (pending) {
                    MiuixText(
                        text = stringResource(R.string.device_share_link_hint),
                        fontSize = 13.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                    )
                    Card {
                        MiuixText(
                            text = share.url,
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            fontSize = 12.sp,
                            color = colorScheme.onSurface,
                        )
                    }
                    Button(
                        onClick = {
                            if (share.url.isNotBlank()) {
                                clipboard.setText(AnnotatedString(share.url))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        MiuixText(stringResource(R.string.device_share_link_copy))
                    }
                } else {
                    ShareInfoRow(stringResource(R.string.device_share_email), share.recipientEmail)
                    ShareInfoRow(
                        stringResource(R.string.used_traffic),
                        formatShareBytes(share.usedBytes),
                    )
                    if (share.isDisabled) {
                        MiuixText(
                            text = stringResource(R.string.device_share_disabled),
                            fontSize = 12.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                onToggleStatus(if (share.isDisabled) "active" else "disabled")
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            MiuixText(
                                stringResource(
                                    if (share.isDisabled) R.string.device_share_enable
                                    else R.string.device_share_disable,
                                ),
                            )
                        }
                        Button(
                            onClick = onDelete,
                            modifier = Modifier.weight(1f),
                        ) {
                            MiuixText(
                                text = stringResource(R.string.delete),
                                color = colorScheme.error,
                            )
                        }
                    }
                }
                if (pending) {
                    Button(
                        onClick = onDelete,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        MiuixText(
                            text = stringResource(R.string.delete),
                            color = colorScheme.error,
                        )
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        UiMode.Material -> {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(text = title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (pending) {
                        Text(stringResource(R.string.device_share_link_hint))
                        Text(share.url, fontSize = 12.sp)
                        MaterialButton(
                            onClick = {
                                if (share.url.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(share.url))
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.device_share_link_copy))
                        }
                    } else {
                        Text(share.recipientEmail)
                        Text(
                            stringResource(R.string.used_traffic) + " " + formatShareBytes(share.usedBytes),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MaterialButton(
                                onClick = {
                                    onToggleStatus(if (share.isDisabled) "active" else "disabled")
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    stringResource(
                                        if (share.isDisabled) R.string.device_share_enable
                                        else R.string.device_share_disable,
                                    ),
                                )
                            }
                        }
                    }
                    MaterialButton(onClick = onDelete, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.delete))
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun ShareInfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        MiuixText(text = label, fontSize = 12.sp, color = colorScheme.onSurfaceVariantSummary)
        Spacer(Modifier.weight(1f))
        MiuixText(text = value, fontSize = 12.sp, color = colorScheme.onSurface)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceSharesPage(
    shares: List<DeviceShare>,
    onBack: () -> Unit,
    onOpenShare: (DeviceShare) -> Unit,
    onCreateShare: () -> Unit,
) {
    when (LocalUiMode.current) {
        UiMode.Miuix -> MiuixScaffold(
            topBar = {
                SmallTopAppBar(
                    title = stringResource(R.string.device_share_section),
                    color = colorScheme.surface,
                    navigationIcon = {
                        MiuixIconButton(onClick = onBack) {
                            top.yukonga.miuix.kmp.basic.Icon(
                                imageVector = MiuixIcons.Back,
                                contentDescription = null,
                                tint = colorScheme.onBackground,
                            )
                        }
                    },
                )
            },
            popupHost = { },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(shares, key = { it.id }) { share ->
                    ShareListRow(share = share, onClick = { onOpenShare(share) })
                }
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onCreateShare),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(shareActionColor(), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                MiuixText(
                                    text = "+",
                                    fontSize = 20.sp,
                                    color = colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            MiuixText(
                                text = stringResource(R.string.device_share_link_title),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        UiMode.Material -> Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.device_share_section)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(shares, key = { it.id }) { share ->
                    ShareListRowMaterial(share = share, onClick = { onOpenShare(share) })
                }
                item {
                    MaterialButton(onClick = onCreateShare, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.device_share_link_title))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareListRow(share: DeviceShare, onClick: () -> Unit) {
    val title = when {
        share.isPending -> stringResource(R.string.device_share_pending)
        share.isDisabled -> stringResource(R.string.device_share_disabled)
        else -> share.recipientName.ifBlank { share.recipientEmail }
    }
    val secondary = when {
        share.isPending -> share.expiresAt
        else -> share.recipientEmail
    }
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(shareAvatarColor(), CircleShape)
                    .border(1.dp, shareAvatarBorderColor(), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (share.isPending) {
                    Image(
                        painter = painterResource(R.drawable.ic_share_pending_user),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(Color(0xFF444343)),
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    MiuixText(
                        text = title.take(1).uppercase(),
                        fontSize = 15.sp,
                        color = if (isInDarkTheme()) Color.Black.copy(alpha = 0.78f)
                        else colorScheme.onSurface,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                MiuixText(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (secondary.isNotBlank()) {
                    MiuixText(
                        text = secondary,
                        fontSize = 11.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            MiuixText(
                text = formatShareBytes(share.usedBytes),
                fontSize = 11.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}

@Composable
private fun ShareListRowMaterial(share: DeviceShare, onClick: () -> Unit) {
    val title = when {
        share.isPending -> stringResource(R.string.device_share_pending)
        share.isDisabled -> stringResource(R.string.device_share_disabled)
        else -> share.recipientName.ifBlank { share.recipientEmail }
    }
    val secondary = if (share.isPending) share.expiresAt else share.recipientEmail
    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(shareAvatarColor(), CircleShape)
                    .border(1.dp, shareAvatarBorderColor(), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (share.isPending) {
                    Image(
                        painter = painterResource(R.drawable.ic_share_pending_user),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(Color(0xFF444343)),
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Text(
                        text = title.take(1).uppercase(),
                        fontSize = 15.sp,
                        color = if (isInDarkTheme()) Color.Black.copy(alpha = 0.78f)
                        else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (secondary.isNotBlank()) {
                    Text(
                        text = secondary,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = formatShareBytes(share.usedBytes),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun shareAvatarColor(): Color = Color.White

@Composable
fun shareAvatarBorderColor(): Color =
    if (isInDarkTheme()) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.08f)

@Composable
fun shareActionColor(): Color =
    if (isInDarkTheme()) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)

@Composable
fun ShareSkeletonTiles(base: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(2) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(5) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(48.dp).background(base, CircleShape))
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier
                                .size(width = 34.dp, height = 8.dp)
                                .background(base, RoundedCornerShape(4.dp)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ShareShimmer(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "share-skeleton")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "share-skeleton-sweep",
    )
    Box(
        modifier = modifier.drawWithContent {
            drawContent()
            val band = size.width * 0.45f
            val start = -band + progress * (size.width + band)
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.28f),
                        Color.Transparent,
                    ),
                    startX = start,
                    endX = start + band,
                ),
            )
        },
    )
}

@Composable
private fun formatShareBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1024 && index < units.lastIndex) {
        value /= 1024
        index++
    }
    return String.format("%.1f %s", value, units[index])
}
