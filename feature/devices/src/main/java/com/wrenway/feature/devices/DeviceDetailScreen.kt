package com.wrenway.feature.devices

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.core.designsystem.component.dialog.rememberConfirmDialog
import com.wrenway.core.model.DeviceShare
import com.wrenway.core.model.Subscription
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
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

    val device = state.devices.firstOrNull { it.id == deviceId }

    LaunchedEffect(deviceId, device?.shared) {
        // Traffic and share management are owner-only endpoints; a shared
        // device would answer 404 and surface a spurious refresh error.
        if (device != null && !device.shared) {
            viewModel.ensureTraffic(deviceId)
            viewModel.ensureShares(deviceId)
            while (true) {
                delay(60_000)
                // Refresh shares so an expired pending link disappears and
                // traffic stays current while the detail page is open.
                viewModel.loadShares(deviceId)
            }
        }
    }

    LaunchedEffect(deviceId, device?.id) {
        if (device == null && state.loadedOnce && !state.refreshing) {
            viewModel.refresh()
        }
    }
    val subscriptions = state.subscriptions.filter { it.deviceId == deviceId }
    val traffic = state.traffic[deviceId] ?: DeviceTrafficState()
    val refreshAll = {
        viewModel.refresh()
        if (device?.shared != true) {
            viewModel.retryTraffic(deviceId)
        }
    }
    var selectedShare by remember { mutableStateOf<DeviceShare?>(null) }
    var showAllShares by remember { mutableStateOf(false) }
    if (showAllShares) {
        DeviceSharesPage(
            shares = state.shares[deviceId].orEmpty(),
            onBack = { showAllShares = false },
            onOpenShare = { selectedShare = it },
            onCreateShare = { viewModel.createShare(deviceId) },
        )
        selectedShare?.let { share ->
            DeviceShareDetailSheet(
                share = share,
                onDismiss = { selectedShare = null },
                onDelete = {
                    viewModel.deleteShare(deviceId, share.id)
                    selectedShare = null
                },
                onToggleStatus = { status ->
                    viewModel.updateShareStatus(deviceId, share.id, status)
                    selectedShare = null
                },
            )
        }
        state.createdShare?.let { share ->
            DeviceShareLinkSheet(share = share, onDismiss = viewModel::dismissCreatedShare)
        }
        return
    }
    var showNewSubscription by remember { mutableStateOf(false) }
    var editingSubscription by remember { mutableStateOf<Subscription?>(null) }
    var detailSubscription by remember { mutableStateOf<Subscription?>(null) }
    var resetTarget by remember { mutableStateOf<Subscription?>(null) }
    var deleteTarget by remember { mutableStateOf<Subscription?>(null) }
    val context = LocalContext.current

    LaunchedEffect(state.createdSubscription) {
        if (state.createdSubscription != null) {
            showNewSubscription = false
        }
    }

    val errorTitle = stringResource(R.string.subscription_action_failed)
    val cancelLabel = stringResource(R.string.cancel)
    val resetTitle = stringResource(R.string.reset_subscription)
    val resetContent = stringResource(R.string.reset_subscription_confirm)
    val resetDialog = rememberConfirmDialog(
        onConfirm = {
            resetTarget?.let { viewModel.resetSubscriptionUsage(it.id) }
            resetTarget = null
        },
        onDismiss = { resetTarget = null },
    )
    val deleteTitle = stringResource(R.string.delete_subscription)
    val deleteLabel = stringResource(R.string.delete)
    val deleteDialog = rememberConfirmDialog(
        onConfirm = {
            deleteTarget?.let { viewModel.deleteSubscription(it) }
            deleteTarget = null
        },
        onDismiss = { deleteTarget = null },
    )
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
                            if (device?.shared != true) {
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
                                shares = state.shares[deviceId].orEmpty(),
                                sharesLoading = deviceId in state.sharesLoading,
                                onCreateShare = { viewModel.createShare(deviceId) },
                                onOpenShare = { selectedShare = it },
                                onShowAllShares = { showAllShares = true },
                                onOpenSubscription = { detailSubscription = it },
                                onEditSubscription = { editingSubscription = it },
                                onResetSubscription = { subscription ->
                                    resetTarget = subscription
                                    resetDialog.showConfirm(
                                        title = resetTitle,
                                        content = resetContent,
                                        confirm = resetTitle,
                                        dismiss = cancelLabel,
                                    )
                                },
                                onDeleteSubscription = { subscription ->
                                    deleteTarget = subscription
                                    deleteDialog.showConfirm(
                                        title = deleteTitle,
                                        content = context.getString(
                                            R.string.delete_subscription_confirm,
                                            subscription.name,
                                        ),
                                        confirm = deleteLabel,
                                        dismiss = cancelLabel,
                                    )
                                },
                            )
                        }
                        state.pendingDeletion?.let { pending ->
                            UndoDeleteBar(
                                subscription = pending,
                                onUndo = viewModel::undoDeleteSubscription,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(16.dp),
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
                            if (device?.shared != true) {
                                IconButton(
                                    onClick = { showNewSubscription = true },
                                    enabled = device != null,
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = addLabel)
                                }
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
                                shares = state.shares[deviceId].orEmpty(),
                                sharesLoading = deviceId in state.sharesLoading,
                                onCreateShare = { viewModel.createShare(deviceId) },
                                onOpenShare = { selectedShare = it },
                                onShowAllShares = { showAllShares = true },
                                onOpenSubscription = { detailSubscription = it },
                                onEditSubscription = { editingSubscription = it },
                                onResetSubscription = { subscription ->
                                    resetTarget = subscription
                                    resetDialog.showConfirm(
                                        title = resetTitle,
                                        content = resetContent,
                                        confirm = resetTitle,
                                        dismiss = cancelLabel,
                                    )
                                },
                                onDeleteSubscription = { subscription ->
                                    deleteTarget = subscription
                                    deleteDialog.showConfirm(
                                        title = deleteTitle,
                                        content = context.getString(
                                            R.string.delete_subscription_confirm,
                                            subscription.name,
                                        ),
                                        confirm = deleteLabel,
                                        dismiss = cancelLabel,
                                    )
                                },
                            )
                        }
                        state.pendingDeletion?.let { pending ->
                            UndoDeleteBar(
                                subscription = pending,
                                onUndo = viewModel::undoDeleteSubscription,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    val editing = editingSubscription
    if ((showNewSubscription || editing != null) && device != null) {
        NewSubscriptionSheet(
            deviceId = device.id,
            editing = editing,
            saving = if (editing != null) state.updating else state.creating,
            onDismiss = {
                if (editing != null) {
                    editingSubscription = null
                } else {
                    showNewSubscription = false
                }
            },
            onSubmit = { id, subscriptionId, name, trafficLimit, upload, download ->
                if (subscriptionId != null) {
                    viewModel.updateSubscription(
                        id = subscriptionId,
                        name = name,
                        trafficLimitBytes = trafficLimit,
                        uploadLimitMbps = upload,
                        downloadLimitMbps = download,
                    ) { saved ->
                        if (saved) editingSubscription = null
                    }
                } else {
                    viewModel.createSubscription(id, name, trafficLimit, upload, download)
                }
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

    selectedShare?.let { share ->
        DeviceShareDetailSheet(
            share = share,
            onDismiss = { selectedShare = null },
            onDelete = {
                viewModel.deleteShare(deviceId, share.id)
                selectedShare = null
            },
            onToggleStatus = { status ->
                viewModel.updateShareStatus(deviceId, share.id, status)
                selectedShare = null
            },
        )
    }

    state.createdShare?.let { share ->
        DeviceShareLinkSheet(share = share, onDismiss = viewModel::dismissCreatedShare)
    }
}

@Composable
private fun UndoDeleteBar(
    subscription: Subscription,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var secondsLeft by remember(subscription.id) { mutableIntStateOf(4) }
    LaunchedEffect(subscription.id) {
        while (secondsLeft > 0) {
            delay(1_000)
            secondsLeft -= 1
        }
    }
    val miuix = LocalUiMode.current == UiMode.Miuix
    val container = if (miuix) {
        MiuixTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val content = if (miuix) {
        MiuixTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val accent = if (miuix) {
        MiuixTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primary
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = container,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.subscription_deleted, subscription.name, secondsLeft),
                modifier = Modifier.weight(1f),
                fontSize = 13.sp,
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.undo),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onUndo)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = accent,
            )
        }
    }
}
