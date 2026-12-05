package com.wrenway.feature.devices

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.core.designsystem.component.dialog.rememberConfirmDialog
import com.wrenway.core.model.Subscription
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceDetailScreen(
    deviceId: String,
    deviceTitle: String,
    onBack: () -> Unit,
    viewModel: DevicesViewModel,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.ensureLoaded()
    }

    LaunchedEffect(deviceId) {
        viewModel.ensureTraffic(deviceId)
    }

    val device = state.devices.firstOrNull { it.id == deviceId }
    val subscriptions = state.subscriptions.filter { it.deviceId == deviceId }
    val traffic = state.traffic[deviceId] ?: DeviceTrafficState()
    val refreshAll = {
        viewModel.refresh()
        viewModel.retryTraffic(deviceId)
    }
    var showNewSubscription by remember { mutableStateOf(false) }
    var detailSubscription by remember { mutableStateOf<Subscription?>(null) }

    LaunchedEffect(state.createdSubscription) {
        if (state.createdSubscription != null) {
            showNewSubscription = false
        }
    }

    val errorTitle = stringResource(R.string.create_subscription_failed)
    val cancelLabel = stringResource(R.string.cancel)
    val errorDialog = rememberConfirmDialog(onConfirm = viewModel::dismissError)
    LaunchedEffect(state.error) {
        state.error?.let {
            errorDialog.showConfirm(
                title = errorTitle,
                content = it,
                confirm = cancelLabel,
            )
        }
    }

    // Title resolves immediately from the route hint, then follows live data.
    val title = detailTitle(device, deviceTitle)
    val addLabel = stringResource(R.string.add_subscription)
    val refreshTexts = listOf(
        stringResource(R.string.pull_pulling),
        stringResource(R.string.pull_released),
        stringResource(R.string.devices_loading),
    )

    when (LocalUiMode.current) {
        UiMode.Miuix -> {
            val pullState = rememberPullToRefreshState()
            Scaffold(
                topBar = {
                    SmallTopAppBar(
                        title = title,
                        color = colorScheme.surface,
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                MiuixIcon(
                                    imageVector = MiuixIcons.Back,
                                    contentDescription = null,
                                    tint = colorScheme.onBackground,
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showNewSubscription = true },
                                enabled = device != null,
                            ) {
                                MiuixIcon(
                                    imageVector = MiuixIcons.Add,
                                    contentDescription = addLabel,
                                    tint = colorScheme.onBackground,
                                )
                            }
                        },
                    )
                },
                popupHost = { },
                contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Horizontal),
            ) { innerPadding ->
                if (device == null) {
                    DeviceDetailLoadingMiuix(innerPadding)
                } else {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.padding(innerPadding),
                    ) {
                        PullToRefresh(
                            isRefreshing = state.refreshing,
                            onRefresh = refreshAll,
                            pullToRefreshState = pullState,
                            contentPadding = PaddingValues(top = 12.dp),
                            refreshTexts = refreshTexts,
                        ) {
                            DeviceDetailBodyMiuix(
                                device = device,
                                subscriptions = subscriptions,
                                traffic = traffic,
                                onRangeChange = { viewModel.selectTrafficRange(deviceId, it) },
                                onRetryTraffic = { viewModel.retryTraffic(deviceId) },
                                onOpenSubscription = { detailSubscription = it },
                            )
                        }
                    }
                }
            }
        }

        UiMode.Material -> {
            androidx.compose.material3.Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null,
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showNewSubscription = true },
                                enabled = device != null,
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = addLabel)
                            }
                        },
                        windowInsets = WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                        ),
                    )
                },
                contentWindowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                ),
            ) { innerPadding ->
                if (device == null) {
                    DeviceDetailLoadingMaterial(innerPadding)
                } else {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.padding(innerPadding),
                    ) {
                        PullToRefreshBox(
                            isRefreshing = state.refreshing,
                            onRefresh = refreshAll,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            DeviceDetailBodyMaterial(
                                device = device,
                                subscriptions = subscriptions,
                                traffic = traffic,
                                onRangeChange = { viewModel.selectTrafficRange(deviceId, it) },
                                onRetryTraffic = { viewModel.retryTraffic(deviceId) },
                                onOpenSubscription = { detailSubscription = it },
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewSubscription && device != null) {
        NewSubscriptionSheet(
            deviceId = device.id,
            creating = state.creating,
            onDismiss = { showNewSubscription = false },
            onCreate = { id, name, traffic, upload, download ->
                viewModel.createSubscription(id, name, traffic, upload, download)
            },
        )
    }

    val created = state.createdSubscription
    if (created != null && created.deviceId == deviceId) {
        SubscriptionDetailSheet(
            subscription = created,
            onDismiss = { viewModel.clearCreatedSubscription() },
        )
    }

    detailSubscription?.let { subscription ->
        SubscriptionDetailSheet(
            subscription = subscription,
            onDismiss = { detailSubscription = null },
        )
    }
}
