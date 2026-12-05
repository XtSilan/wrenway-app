package com.wrenway.app.ui.screen.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wrenway.app.R
import com.wrenway.core.designsystem.component.material.SegmentedColumn
import com.wrenway.core.designsystem.component.material.SegmentedListItem
import com.wrenway.core.model.Device
import com.wrenway.core.model.IpInfo
import com.wrenway.feature.devices.DeviceCardIcon
import com.wrenway.feature.devices.devicePrimaryName
import com.wrenway.feature.devices.deviceSecondaryName
import com.wrenway.feature.devices.rememberDeviceIcon
import com.wrenway.proxy.ProxyMode
import com.wrenway.proxy.ProxyTraffic

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomePagerMaterial(
    state: HomeUiState,
    actions: HomeActions,
    bottomInnerPadding: Dp,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val updateNotice = rememberUpdateNotice(state, actions)
    val haptic = LocalHapticFeedback.current
    var retainedUpdateNotice by remember { mutableStateOf<UpdateNoticeUi?>(null) }
    var retainedNotice by remember { mutableStateOf<HomeNotice?>(null) }
    var showDevicePicker by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(updateNotice) {
        if (updateNotice != null) retainedUpdateNotice = updateNotice
    }
    LaunchedEffect(state.notice) {
        val notice = state.notice
        if (notice != null) retainedNotice = notice
    }
    AutoDismissNotice(state, actions)

    Scaffold(
        topBar = { TopBar(scrollBehavior = scrollBehavior) },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AnimatedVisibility(
                visible = updateNotice != null,
                enter = fadeIn() + expandVertically(),
                exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(120)),
            ) {
                retainedUpdateNotice?.let { notice ->
                    NoticeCapsuleMaterial(
                        message = notice.message,
                        actionText = notice.actionText,
                        onAction = notice.action,
                        onDismiss = actions.onDismissUpdate,
                        isError = state.updateState.error != null &&
                            !state.updateState.downloading &&
                            !state.updateState.downloaded,
                    )
                }
            }
            AnimatedVisibility(
                visible = state.notice != null,
                enter = fadeIn() + expandVertically(),
                exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(120)),
            ) {
                retainedNotice?.let { notice ->
                    NoticeCapsuleMaterial(
                        message = notice.message,
                        actionText = null,
                        onAction = null,
                        onDismiss = { actions.onDismissNotice(notice.id) },
                        isError = true,
                    )
                }
            }
            ConnectCapsuleMaterial(state) {
                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                actions.onConnectClick()
            }
            if (state.connected) {
                ModeCardsMaterial(state.proxyMode) { mode ->
                    haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                    actions.onSwitchMode(mode)
                }
            }
            DeviceSelectorCardMaterial(state, onClick = { showDevicePicker = true })
            IpCurrentCardMaterial(state.ipInfo, state.ipInfoLoading)
            IpIspCardMaterial(state.ipInfo)
            IpLocationCardMaterial(state.ipInfo)
            TrafficCardMaterial(state.traffic, state.connected)
            LearnMoreCard(onOpenUrl = actions.onOpenUrl)
            Spacer(Modifier.height(bottomInnerPadding))
        }
    }

    if (showDevicePicker) {
        DevicePickerSheetMaterial(
            devices = state.devices,
            selectedId = state.selectedDeviceId,
            loading = state.devicesLoading,
            onSelect = { device ->
                actions.onSelectDevice(device)
                showDevicePicker = false
            },
            onDismiss = { showDevicePicker = false },
        )
    }
}

@Composable
private fun NoticeCapsuleMaterial(
    message: String,
    actionText: String?,
    onAction: (() -> Unit)?,
    onDismiss: () -> Unit,
    isError: Boolean,
) {
    val container = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val content = MaterialTheme.colorScheme.contentColorFor(container)

    SwipeDismissBox(onDismiss = onDismiss) { modifier ->
        Surface(
            modifier = modifier.fillMaxWidth(),
            color = container,
            contentColor = content,
            shape = MaterialTheme.shapes.large,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = message,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (actionText != null && onAction != null) {
                    Text(
                        text = actionText,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .clickable(onClick = onAction),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectCapsuleMaterial(state: HomeUiState, onClick: () -> Unit) {
    val active = state.connected || state.connecting
    val containerColor = if (active) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = MaterialTheme.colorScheme.contentColorFor(containerColor)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        color = containerColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.large,
    ) {
        ListItem(
            leadingContent = {
                Icon(
                    imageVector = if (active) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                    contentDescription = connectTitle(state),
                )
            },
            supportingContent = {
                Column {
                    val subtitle = connectSubtitleParts(state)
                    if (subtitle.protocol != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = subtitle.protocol,
                                modifier = Modifier.width(52.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                textAlign = TextAlign.Start,
                            )
                            Text(
                                text = subtitle.text,
                                modifier = Modifier.width(84.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                textAlign = TextAlign.Start,
                            )
                        }
                    } else {
                        Text(
                            text = subtitle.text,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (state.connected) {
                        Text(
                            text = stringResource(
                                R.string.home_capsule_traffic,
                                formatBytes(state.traffic.uploadTotal),
                                formatBytes(state.traffic.downloadTotal),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor.copy(alpha = 0.72f),
                        )
                    }
                }
            },
            verticalAlignment = Alignment.CenterVertically,
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent,
                contentColor = contentColor,
                leadingContentColor = contentColor,
                supportingContentColor = contentColor.copy(alpha = 0.7f),
            ),
            elevation = ListItemDefaults.elevation(),
            content = { Text(connectTitle(state), style = MaterialTheme.typography.titleMediumEmphasized) },
        )
    }
}

@Composable
private fun DeviceSelectorCardMaterial(state: HomeUiState, onClick: () -> Unit) {
    val device = state.selectedDevice
    val icon = device?.let { rememberDeviceIcon(it) }

    SegmentedColumn(content = listOf {
        SegmentedListItem(
            onClick = onClick,
            headlineContent = {
                Text(
                    device?.let { devicePrimaryName(it) }
                        ?: stringResource(R.string.home_select_device),
                )
            },
            supportingContent = {
                Text(
                    when {
                        device != null -> "${deviceSecondaryName(device)} · ${deviceStatusText(device)}"
                        state.devicesLoading -> stringResource(R.string.home_devices_loading)
                        else -> stringResource(R.string.home_select_device_summary)
                    },
                )
            },
            leadingContent = {
                if (device != null) {
                    DeviceCardIcon(device = device, bitmap = icon)
                } else {
                    Icon(Icons.Rounded.Devices, contentDescription = null, modifier = Modifier.size(24.dp))
                }
            },
            trailingContent = {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            },
        )
    })
}

@Composable
private fun ModeCardsMaterial(mode: ProxyMode, onSwitch: (ProxyMode) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModeCardMaterial(
            modifier = Modifier.weight(1f),
            icon = Icons.Rounded.Public,
            title = stringResource(R.string.home_mode_global),
            selected = mode == ProxyMode.GLOBAL,
            onClick = { onSwitch(ProxyMode.GLOBAL) },
        )
        ModeCardMaterial(
            modifier = Modifier.weight(1f),
            icon = Icons.Rounded.Home,
            title = stringResource(R.string.home_mode_lan),
            selected = mode == ProxyMode.LAN,
            onClick = { onSwitch(ProxyMode.LAN) },
        )
    }
}

@Composable
private fun ModeCardMaterial(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val container = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val content = MaterialTheme.colorScheme.contentColorFor(container)

    Surface(
        modifier = modifier,
        onClick = onClick,
        color = container,
        contentColor = content,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DevicePickerSheetMaterial(
    devices: List<Device>,
    selectedId: String?,
    loading: Boolean,
    onSelect: (Device) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(devices, query) {
        if (query.isBlank()) {
            devices
        } else {
            devices.filter {
                it.agentName.contains(query, ignoreCase = true) ||
                    it.name.contains(query, ignoreCase = true) ||
                    it.hostname.contains(query, ignoreCase = true)
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        LazyColumn(modifier = Modifier.padding(bottom = 24.dp)) {
            item {
                Text(
                    text = stringResource(R.string.home_device_picker_title),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    label = { Text(stringResource(R.string.home_device_search)) },
                    singleLine = true,
                )
            }
            when {
                devices.isEmpty() && loading -> item {
                    Text(
                        text = stringResource(R.string.home_devices_loading),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                filtered.isEmpty() -> item {
                    Text(
                        text = stringResource(R.string.home_devices_empty),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                else -> items(filtered, key = { it.id }) { device ->
                    val icon = rememberDeviceIcon(device)
                    ListItem(
                        headlineContent = { Text(devicePrimaryName(device)) },
                        supportingContent = { Text("${deviceSecondaryName(device)} · ${deviceStatusText(device)}") },
                        leadingContent = { DeviceCardIcon(device = device, bitmap = icon) },
                        modifier = Modifier.clickable { onSelect(device) },
                        colors = ListItemDefaults.colors(
                            headlineColor = if (device.id == selectedId) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun TopBar(
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    LargeFlexibleTopAppBar(
        title = { Text(stringResource(R.string.app_name)) },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            scrolledContainerColor = MaterialTheme.colorScheme.surface
        ),
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        scrollBehavior = scrollBehavior
    )
}

@Composable
private fun LearnMoreCard(onOpenUrl: (String) -> Unit) {
    val url = stringResource(R.string.home_learn_more_url)
    SegmentedColumn(content = listOf {
        SegmentedListItem(
            onClick = { onOpenUrl(url) },
            headlineContent = {
                Text(stringResource(R.string.home_learn_more_title, stringResource(R.string.app_name)))
            },
            supportingContent = { Text(stringResource(R.string.home_learn_more_summary)) },
            leadingContent = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
            },
            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        )
    })
}

@Composable
private fun TrafficCardMaterial(traffic: ProxyTraffic, connected: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_traffic_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                if (connected) {
                    Text(
                        text = stringResource(R.string.home_status_normal),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF36D167),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LiveTrafficChart(
                samples = traffic.samples,
                uploadColor = TrafficUploadColor,
                downloadColor = TrafficDownloadColor,
                gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                windowLabel = stringResource(R.string.home_traffic_window),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SpeedStatMaterial(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.ArrowUpward,
                    color = TrafficUploadColor,
                    speed = traffic.uploadSpeed,
                    label = stringResource(R.string.home_traffic_upload),
                )
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(30.dp)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                )
                SpeedStatMaterial(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Rounded.ArrowDownward,
                    color = TrafficDownloadColor,
                    speed = traffic.downloadSpeed,
                    label = stringResource(R.string.home_traffic_download),
                )
            }
        }
    }
}

@Composable
private fun SpeedStatMaterial(
    modifier: Modifier,
    icon: ImageVector,
    color: Color,
    speed: Long,
    label: String,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = color,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = formatSpeed(speed),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = color,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun IpCurrentCardMaterial(info: IpInfo?, loading: Boolean) {
    val ipValue = info?.ip ?: if (loading) "…" else stringResource(R.string.home_ip_unavailable)
    val flag = if (info != null) countryFlag(info.countryCode) else "🌐"

    SegmentedColumn(content = listOf {
        SegmentedListItem(
            onClick = {},
            headlineContent = { Text(stringResource(R.string.home_current_ip)) },
            supportingContent = { Text(ipValue) },
            leadingContent = {
                Text(text = flag, style = MaterialTheme.typography.headlineSmall)
            },
            trailingContent = {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            },
        )
    })
}

@Composable
private fun IpIspCardMaterial(info: IpInfo?) {
    SegmentedColumn(content = listOf {
        SegmentedListItem(
            onClick = {},
            headlineContent = { Text(stringResource(R.string.home_ip_isp)) },
            supportingContent = { Text(info?.isp?.takeIf { it.isNotBlank() } ?: "—") },
            leadingContent = {
                Icon(Icons.Rounded.CellTower, contentDescription = null)
            },
            trailingContent = {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            },
        )
    })
}

@Composable
private fun IpLocationCardMaterial(info: IpInfo?) {
    SegmentedColumn(content = listOf {
        SegmentedListItem(
            onClick = {},
            headlineContent = { Text(stringResource(R.string.home_ip_location)) },
            supportingContent = { Text(info?.location?.takeIf { it.isNotBlank() } ?: "—") },
            leadingContent = {
                Icon(Icons.Rounded.LocationOn, contentDescription = null)
            },
            trailingContent = {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            },
        )
    })
}
