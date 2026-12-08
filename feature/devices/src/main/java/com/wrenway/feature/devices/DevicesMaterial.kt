package com.wrenway.feature.devices

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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
import com.wrenway.core.model.Device
import com.wrenway.core.model.DeviceStatus
import kotlinx.coroutines.launch

private val ReorderSpring = spring<Float>(stiffness = Spring.StiffnessMediumLow)
private val SnapBackSpring = spring<Offset>(stiffness = Spring.StiffnessMedium)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicesMaterial(
    state: DevicesUiState,
    bottomInnerPadding: Dp,
    onRefresh: () -> Unit,
    onAddDevice: () -> Unit,
    onOpenDevice: (String) -> Unit,
    onLongPressDevice: (Device) -> Unit,
    onMoveDevice: (Int, Int) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val addLabel = stringResource(R.string.add_device)

    Scaffold(
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.devices_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                actions = {
                    IconButton(onClick = onAddDevice) {
                        Icon(Icons.Rounded.Add, contentDescription = addLabel)
                    }
                },
                windowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                ),
                scrollBehavior = scrollBehavior,
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
        ),
    ) { paddingValues ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val columnCount = rememberDeviceGridColumnCount(maxWidth)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columnCount),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 12.dp,
                        bottom = bottomInnerPadding + 12.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.loadedOnce && state.devices.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            DeviceListEmptyStateMaterial()
                        }
                    }
                    itemsIndexed(state.devices, key = { _, device -> device.id }) { index, device ->
                        DeviceCardMaterial(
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

@Composable
private fun DeviceListEmptyStateMaterial() {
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
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.devices_empty_hint),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LazyGridItemScope.DeviceCardMaterial(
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
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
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
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = deviceSecondaryName(device),
                        modifier = Modifier.weight(1f),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = deviceStatusLabel(device.status),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
