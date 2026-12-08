package com.wrenway.feature.devices

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wrenway.core.designsystem.theme.LocalEnableBlur
import com.wrenway.core.designsystem.util.BlurredBar
import com.wrenway.core.designsystem.util.rememberBlurBackdrop
import com.wrenway.core.model.Device
import com.wrenway.core.model.DeviceStatus
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val ReorderSpring = spring<Float>(stiffness = Spring.StiffnessMediumLow)
private val SnapBackSpring = spring<Offset>(stiffness = Spring.StiffnessMedium)

@Composable
fun DevicesMiuix(
    state: DevicesUiState,
    bottomInnerPadding: Dp,
    onRefresh: () -> Unit,
    onAddDevice: () -> Unit,
    onOpenDevice: (String) -> Unit,
    onLongPressDevice: (Device) -> Unit,
    onMoveDevice: (Int, Int) -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val blurActive = backdrop != null
    val barColor = if (blurActive) Color.Transparent else colorScheme.surface
    val pullState = rememberPullToRefreshState()
    val pullProgress = remember { mutableFloatStateOf(0f) }
    val refreshTexts = listOf(
        stringResource(R.string.pull_pulling),
        stringResource(R.string.pull_released),
        stringResource(R.string.devices_loading),
    )
    val addLabel = stringResource(R.string.add_device)

    Scaffold(
        topBar = {
            BlurredBar(backdrop) {
                TopAppBar(
                    color = barColor,
                    title = stringResource(R.string.devices_title),
                    scrollBehavior = scrollBehavior,
                    actions = {
                        IconButton(onClick = onAddDevice) {
                            Icon(
                                imageVector = MiuixIcons.Add,
                                contentDescription = addLabel,
                                tint = colorScheme.onBackground,
                            )
                        }
                    },
                )
            }
        },
        popupHost = { },
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val contentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding(),
            bottom = bottomInnerPadding,
        )
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            PullToRefresh(
                isRefreshing = state.refreshing,
                onRefresh = onRefresh,
                pullToRefreshState = pullState,
                contentPadding = contentPadding,
                refreshTexts = refreshTexts,
                onPullProgress = { pullProgress.floatValue = it },
            ) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val columnCount = rememberDeviceGridColumnCount(maxWidth)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columnCount),
                        modifier = Modifier
                            .fillMaxSize()
                            .scrollEndHaptic()
                            .overScrollVertical()
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = contentPadding.calculateTopPadding() + 12.dp,
                            bottom = contentPadding.calculateBottomPadding() + 12.dp,
                        ),
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                        overscrollEffect = null,
                    ) {
                        if (state.loadedOnce && state.devices.isEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                DeviceListEmptyStateMiuix()
                            }
                        }
                        itemsIndexed(state.devices, key = { _, device -> device.id }) { index, device ->
                            DeviceCardMiuix(
                                device = device,
                                index = index,
                                itemCount = state.devices.size,
                                columnCount = columnCount,
                                onOpen = { onOpenDevice(device.id) },
                                onLongPress = { onLongPressDevice(device) },
                                onMove = onMoveDevice,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceListEmptyStateMiuix() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.devices_empty),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = colorScheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.devices_empty_hint),
            fontSize = 12.sp,
            color = colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun LazyGridItemScope.DeviceCardMiuix(
    device: Device,
    index: Int,
    itemCount: Int,
    columnCount: Int,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onMove: (Int, Int) -> Unit,
) {
    var dragging by remember { mutableStateOf(false) }
    val translation = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    val scale by animateFloatAsState(
        targetValue = if (dragging) 1.04f else 1f,
        animationSpec = ReorderSpring,
        label = "device-card-scale",
    )
    val haptic = LocalHapticFeedback.current
    val spacingPx = with(LocalDensity.current) { 12.dp.toPx() }
    val icon = rememberDeviceIcon(device)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(521f / 375f)
            .animateItem(
                placementSpec = if (dragging) null else androidx.compose.animation.core.spring(
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
            .graphicsLayer {
                translationX = translation.value.x
                translationY = translation.value.y
                scaleX = scale
                scaleY = scale
                alpha = if (device.status == DeviceStatus.OFFLINE) 0.47f else 1f
            }
            .reorderableDeviceCard(
                deviceId = device.id,
                index = index,
                itemCount = itemCount,
                columnCount = columnCount,
                itemSpacingPx = spacingPx,
                hapticFeedback = haptic,
                onOpen = onOpen,
                onLongPressMenu = onLongPress,
                onMove = onMove,
                onDraggingChange = { active ->
                    dragging = active
                    if (!active) {
                        scope.launch { translation.animateTo(Offset.Zero, SnapBackSpring) }
                    }
                },
                onDragOffsetChange = { offset ->
                    scope.launch { translation.snapTo(offset) }
                },
            ),
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            DeviceCardIcon(
                device = device,
                bitmap = icon,
                modifier = Modifier.align(Alignment.TopStart),
            )
            if (device.shared || device.sharing) {
                SharedRibbon(
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 53.dp, y = (-11).dp),
                )
            }
            Column(modifier = Modifier.align(Alignment.BottomStart)) {
                Text(
                    text = devicePrimaryName(device),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = deviceSecondaryName(device),
                        modifier = Modifier.weight(1f),
                        fontSize = 11.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = deviceStatusLabel(device.status),
                        fontSize = 10.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
