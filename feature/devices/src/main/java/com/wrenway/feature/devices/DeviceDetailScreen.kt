package com.wrenway.feature.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.core.designsystem.component.dialog.rememberConfirmDialog
import com.wrenway.core.model.Device
import com.wrenway.core.model.Subscription
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@Composable
fun DeviceDetailScreen(
    deviceId: String,
    onBack: () -> Unit,
) {
    val viewModel = viewModel<DevicesViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.ensureLoaded()
    }

    val device = state.devices.firstOrNull { it.id == deviceId }
    val subscriptions = state.subscriptions.filter { it.deviceId == deviceId }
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

    val addLabel = stringResource(R.string.add_subscription)
    when (LocalUiMode.current) {
        UiMode.Miuix -> {
            Scaffold(
                topBar = {
                    SmallTopAppBar(
                        title = device?.let { devicePrimaryName(it) }
                            ?: stringResource(R.string.devices_title),
                        color = colorScheme.surface,
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(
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
                                Icon(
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
                DeviceDetailContentMiuix(
                    device = device,
                    subscriptions = subscriptions,
                    innerPadding = innerPadding,
                    onOpenSubscription = { detailSubscription = it },
                )
            }
        }

        UiMode.Material -> {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = device?.let { devicePrimaryName(it) }
                                    ?: stringResource(R.string.devices_title),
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
                DeviceDetailContentMaterial(
                    device = device,
                    subscriptions = subscriptions,
                    innerPadding = innerPadding,
                    onOpenSubscription = { detailSubscription = it },
                )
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

@Composable
private fun DeviceDetailContentMiuix(
    device: Device?,
    subscriptions: List<Subscription>,
    innerPadding: androidx.compose.foundation.layout.PaddingValues,
    onOpenSubscription: (Subscription) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(innerPadding)
            .padding(horizontal = 12.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        if (device != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    InfoRowMiuix(
                        stringResource(R.string.device_model),
                        device.hostname.ifBlank { stringResource(R.string.not_reported) },
                    )
                    InfoRowMiuix(
                        stringResource(R.string.agent_name),
                        device.agentName.ifBlank { stringResource(R.string.not_reported) },
                    )
                    InfoRowMiuix(
                        stringResource(R.string.agent_version),
                        device.agentVersion.ifBlank { stringResource(R.string.not_reported) },
                    )
                    InfoRowMiuix(stringResource(R.string.device_id), device.id)
                }
            }
        }
        subscriptions.forEach { subscription ->
            Spacer(Modifier.height(12.dp))
            SubscriptionCardMiuix(subscription, onClick = { onOpenSubscription(subscription) })
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DeviceDetailContentMaterial(
    device: Device?,
    subscriptions: List<Subscription>,
    innerPadding: androidx.compose.foundation.layout.PaddingValues,
    onOpenSubscription: (Subscription) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(innerPadding)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        if (device != null) {
            androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    InfoRowMaterial(
                        stringResource(R.string.device_model),
                        device.hostname.ifBlank { stringResource(R.string.not_reported) },
                    )
                    InfoRowMaterial(
                        stringResource(R.string.agent_name),
                        device.agentName.ifBlank { stringResource(R.string.not_reported) },
                    )
                    InfoRowMaterial(
                        stringResource(R.string.agent_version),
                        device.agentVersion.ifBlank { stringResource(R.string.not_reported) },
                    )
                    InfoRowMaterial(stringResource(R.string.device_id), device.id)
                }
            }
        }
        subscriptions.forEach { subscription ->
            Spacer(Modifier.height(12.dp))
            SubscriptionCardMaterial(subscription, onClick = { onOpenSubscription(subscription) })
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun InfoRowMiuix(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiuixText(
            text = label,
            modifier = Modifier.width(92.dp),
            fontSize = 12.sp,
            color = colorScheme.onSurfaceVariantSummary,
        )
        MiuixText(
            text = value,
            fontSize = 12.sp,
            color = colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun InfoRowMaterial(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.width(92.dp),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SubscriptionCardMiuix(subscription: Subscription, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            MiuixText(
                text = subscription.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MiuixText(
                    text = "${formatBytes(subscription.traffic.usedBytes)} / " +
                        formatLimit(subscription.traffic.limitBytes),
                    modifier = Modifier.weight(1f),
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
                MiuixText(
                    text = stringResource(subscriptionStatusLabel(subscription.status)),
                    fontSize = 10.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun SubscriptionCardMaterial(subscription: Subscription, onClick: () -> Unit) {
    androidx.compose.material3.Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text = subscription.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${formatBytes(subscription.traffic.usedBytes)} / " +
                        formatLimit(subscription.traffic.limitBytes),
                    modifier = Modifier.weight(1f),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(subscriptionStatusLabel(subscription.status)),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
