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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Public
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
import androidx.compose.ui.unit.sp
import com.wrenway.app.R
import com.wrenway.core.designsystem.theme.LocalEnableBlur
import com.wrenway.core.designsystem.util.BlurredBar
import com.wrenway.core.designsystem.util.rememberBlurBackdrop
import com.wrenway.core.model.Device
import com.wrenway.core.model.IpInfo
import com.wrenway.feature.devices.DeviceCardIcon
import com.wrenway.feature.devices.devicePrimaryName
import com.wrenway.feature.devices.deviceSecondaryName
import com.wrenway.feature.devices.rememberDeviceIcon
import com.wrenway.proxy.ProxyMode
import com.wrenway.proxy.ProxyTraffic
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.window.WindowBottomSheet

@Composable
fun HomePagerMiuix(
    state: HomeUiState,
    actions: HomeActions,
    bottomInnerPadding: Dp,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else colorScheme.surface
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
        topBar = {
            TopBar(
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
                barColor = barColor,
            )
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout).only(WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .padding(horizontal = 12.dp),
                contentPadding = innerPadding,
                overscrollEffect = null,
            ) {
                item {
                    Column(
                        modifier = Modifier.padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AnimatedVisibility(
                            visible = updateNotice != null,
                            enter = fadeIn() + expandVertically(),
                            exit = shrinkVertically(animationSpec = tween(180)) + fadeOut(animationSpec = tween(120)),
                        ) {
                            retainedUpdateNotice?.let { notice ->
                                NoticeCapsuleMiuix(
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
                                NoticeCapsuleMiuix(
                                    message = notice.message,
                                    actionText = null,
                                    onAction = null,
                                    onDismiss = { actions.onDismissNotice(notice.id) },
                                    isError = true,
                                )
                            }
                        }
                        ConnectCapsuleMiuix(state) {
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            actions.onConnectClick()
                        }
                        if (state.connected) {
                            ModeCardsMiuix(state.proxyMode) { mode ->
                                haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                                actions.onSwitchMode(mode)
                            }
                        }
                        DeviceSelectorCardMiuix(state, onClick = { showDevicePicker = true })
                        IpCurrentCardMiuix(state.ipInfo, state.ipInfoLoading)
                        IpIspCardMiuix(state.ipInfo)
                        IpLocationCardMiuix(state.ipInfo)
                        TrafficCardMiuix(state.traffic, state.connected)
                        LearnMoreCard(onOpenUrl = actions.onOpenUrl)
                    }
                    Spacer(Modifier.height(bottomInnerPadding))
                }
            }
        }
    }

    if (showDevicePicker) {
        DevicePickerSheetMiuix(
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
private fun NoticeCapsuleMiuix(
    message: String,
    actionText: String?,
    onAction: (() -> Unit)?,
    onDismiss: () -> Unit,
    isError: Boolean,
) {
    val container = if (isError) colorScheme.errorContainer else colorScheme.tertiaryContainer
    val content = if (isError) colorScheme.onErrorContainer else colorScheme.onTertiaryContainer

    SwipeDismissBox(onDismiss = onDismiss) { modifier ->
        Card(
            modifier = modifier.fillMaxWidth(),
            colors = CardDefaults.defaultColors(color = container, contentColor = content),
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
                    fontSize = 14.sp,
                    color = content,
                )
                if (actionText != null && onAction != null) {
                    Text(
                        text = actionText,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .clickable(onClick = onAction),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = content,
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectCapsuleMiuix(state: HomeUiState, onClick: () -> Unit) {
    val active = state.connected || state.connecting
    val iconColor = if (active) Color(0xFF36D167) else Color(0xFFF72727)
    val containerColor = if (active) Color(0xFFDFFAE4) else Color(0xFFF8E2E2)
    val textColor = Color(0xFF111111)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.defaultColors(color = containerColor),
            onClick = onClick,
            showIndication = true,
            pressFeedbackType = PressFeedbackType.Tilt,
        ) {
            Box {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(27.dp, 31.dp),
                    contentAlignment = Alignment.BottomEnd,
                ) {
                    Icon(
                        modifier = Modifier.size(110.dp),
                        imageVector =
                            if (active) Icons.Rounded.CheckCircleOutline else Icons.Rounded.Cancel,
                        tint = iconColor,
                        contentDescription = null,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp, 14.dp),
                    contentAlignment = Alignment.TopStart,
                ) {
                    Column(modifier = Modifier.padding(end = 82.dp)) {
                        Text(
                            text = connectTitle(state),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor,
                        )
                        Spacer(Modifier.height(1.dp))
                        val subtitle = connectSubtitleParts(state)
                        if (subtitle.protocol != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = subtitle.protocol,
                                    modifier = Modifier.width(52.dp),
                                    fontSize = 15.sp,
                                    color = textColor,
                                    maxLines = 1,
                                    textAlign = TextAlign.Start,
                                )
                                Text(
                                    text = subtitle.text,
                                    modifier = Modifier.width(84.dp),
                                    fontSize = 15.sp,
                                    color = textColor,
                                    maxLines = 1,
                                    textAlign = TextAlign.Start,
                                )
                            }
                        } else {
                            Text(
                                text = subtitle.text,
                                fontSize = 15.sp,
                                color = textColor,
                            )
                        }
                        if (state.connected) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(
                                    R.string.home_capsule_traffic,
                                    formatBytes(state.traffic.uploadTotal),
                                    formatBytes(state.traffic.downloadTotal),
                                ),
                                fontSize = 12.sp,
                                color = textColor.copy(alpha = 0.72f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceSelectorCardMiuix(state: HomeUiState, onClick: () -> Unit) {
    val device = state.selectedDevice
    val icon = device?.let { rememberDeviceIcon(it) }

    Card(modifier = Modifier.fillMaxWidth()) {
        ArrowPreference(
            title = device?.let { devicePrimaryName(it) }
                ?: stringResource(R.string.home_select_device),
            summary = when {
                device != null -> "${deviceSecondaryName(device)} · ${deviceStatusText(device)}"
                state.devicesLoading -> stringResource(R.string.home_devices_loading)
                else -> stringResource(R.string.home_select_device_summary)
            },
            startAction = {
                if (device != null) {
                    DeviceCardIcon(
                        device = device,
                        bitmap = icon,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Devices,
                        modifier = Modifier.padding(end = 6.dp).size(24.dp),
                        tint = colorScheme.onBackground,
                        contentDescription = null,
                    )
                }
            },
            onClick = onClick,
        )
    }
}

@Composable
private fun ModeCardsMiuix(mode: ProxyMode, onSwitch: (ProxyMode) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModeCardMiuix(
            modifier = Modifier.weight(1f),
            icon = Icons.Rounded.Public,
            title = stringResource(R.string.home_mode_global),
            selected = mode == ProxyMode.GLOBAL,
            onClick = { onSwitch(ProxyMode.GLOBAL) },
        )
        ModeCardMiuix(
            modifier = Modifier.weight(1f),
            icon = Icons.Rounded.Home,
            title = stringResource(R.string.home_mode_lan),
            selected = mode == ProxyMode.LAN,
            onClick = { onSwitch(ProxyMode.LAN) },
        )
    }
}

@Composable
private fun ModeCardMiuix(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val container = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh
    val content = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceContainerHigh

    Card(
        modifier = modifier,
        colors = CardDefaults.defaultColors(color = container, contentColor = content),
        onClick = onClick,
        showIndication = true,
        pressFeedbackType = PressFeedbackType.Sink,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                modifier = Modifier.size(26.dp),
                tint = content,
                contentDescription = null,
            )
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = content,
            )
        }
    }
}

@Composable
private fun DevicePickerSheetMiuix(
    devices: List<Device>,
    selectedId: String?,
    loading: Boolean,
    onSelect: (Device) -> Unit,
    onDismiss: () -> Unit,
) {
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

    WindowBottomSheet(
        show = true,
        onDismissRequest = onDismiss,
        insideMargin = androidx.compose.ui.unit.DpSize(20.dp, 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.home_device_picker_title),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
            )
            TextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                label = stringResource(R.string.home_device_search),
                singleLine = true,
            )
            when {
                devices.isEmpty() && loading -> Text(
                    text = stringResource(R.string.home_devices_loading),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    fontSize = 14.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
                filtered.isEmpty() -> Text(
                    text = stringResource(R.string.home_devices_empty),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    fontSize = 14.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
                else -> filtered.forEach { device ->
                    val icon = rememberDeviceIcon(device)
                    ArrowPreference(
                        title = devicePrimaryName(device),
                        summary = "${deviceSecondaryName(device)} · ${deviceStatusText(device)}",
                        titleColor = top.yukonga.miuix.kmp.basic.BasicComponentDefaults.titleColor(
                            color = if (device.id == selectedId) colorScheme.primary else colorScheme.onSurface,
                        ),
                        startAction = {
                            DeviceCardIcon(
                                device = device,
                                bitmap = icon,
                                modifier = Modifier.padding(end = 6.dp),
                            )
                        },
                        onClick = { onSelect(device) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TopBar(
    scrollBehavior: ScrollBehavior,
    backdrop: LayerBackdrop?,
    barColor: Color,
) {
    BlurredBar(backdrop) {
        TopAppBar(
            color = barColor,
            title = stringResource(R.string.app_name),
            scrollBehavior = scrollBehavior
        )
    }
}

@Composable
private fun LearnMoreCard(
    onOpenUrl: (String) -> Unit,
) {
    val url = stringResource(R.string.home_learn_more_url)
    Card(modifier = Modifier.fillMaxWidth()) {
        ArrowPreference(
            title = stringResource(R.string.home_learn_more_title, stringResource(R.string.app_name)),
            summary = stringResource(R.string.home_learn_more_summary),
            startAction = {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                    modifier = Modifier.padding(end = 6.dp).size(24.dp),
                    tint = colorScheme.onBackground,
                    contentDescription = null,
                )
            },
            onClick = { onOpenUrl(url) }
        )
    }
}

@Composable
private fun TrafficCardMiuix(traffic: ProxyTraffic, connected: Boolean) {
    Card(modifier = Modifier.fillMaxWidth()) {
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
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                )
                Spacer(Modifier.weight(1f))
                if (connected) {
                    Text(
                        text = stringResource(R.string.home_status_normal),
                        fontSize = 11.sp,
                        color = Color(0xFF36D167),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LiveTrafficChart(
                samples = traffic.samples,
                uploadColor = TrafficUploadColor,
                downloadColor = TrafficDownloadColor,
                gridColor = colorScheme.onSurface.copy(alpha = 0.08f),
                labelColor = colorScheme.onSurfaceVariantSummary,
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
                SpeedStatMiuix(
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
                        .background(colorScheme.onSurface.copy(alpha = 0.12f)),
                )
                SpeedStatMiuix(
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
private fun SpeedStatMiuix(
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
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = color,
            )
        }
        Text(
            text = label,
            fontSize = 11.sp,
            color = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun IpCurrentCardMiuix(info: IpInfo?, loading: Boolean) {
    val ipValue = info?.ip ?: if (loading) "…" else stringResource(R.string.home_ip_unavailable)

    Card(modifier = Modifier.fillMaxWidth()) {
        ArrowPreference(
            title = stringResource(R.string.home_current_ip),
            summary = ipValue,
            startAction = {
                Text(
                    text = if (info != null) countryFlag(info.countryCode) else "🌐",
                    fontSize = 22.sp,
                    modifier = Modifier.padding(end = 6.dp),
                )
            },
            onClick = {},
        )
    }
}

@Composable
private fun IpIspCardMiuix(info: IpInfo?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        ArrowPreference(
            title = stringResource(R.string.home_ip_isp),
            summary = info?.isp?.takeIf { it.isNotBlank() } ?: "—",
            startAction = {
                Icon(
                    imageVector = Icons.Rounded.CellTower,
                    modifier = Modifier.padding(end = 6.dp).size(24.dp),
                    tint = colorScheme.onBackground,
                    contentDescription = null,
                )
            },
            onClick = {},
        )
    }
}

@Composable
private fun IpLocationCardMiuix(info: IpInfo?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        ArrowPreference(
            title = stringResource(R.string.home_ip_location),
            summary = info?.location?.takeIf { it.isNotBlank() } ?: "—",
            startAction = {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    modifier = Modifier.padding(end = 6.dp).size(24.dp),
                    tint = colorScheme.onBackground,
                    contentDescription = null,
                )
            },
            onClick = {},
        )
    }
}
