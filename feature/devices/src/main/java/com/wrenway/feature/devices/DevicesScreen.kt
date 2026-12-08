package com.wrenway.feature.devices

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.core.designsystem.component.dialog.rememberConfirmDialog
import com.wrenway.core.model.Device

@Composable
fun DevicePager(
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean,
    onOpenDevice: (Device) -> Unit,
    viewModel: DevicesViewModel = viewModel<DevicesViewModel>(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(isCurrentPage) {
        if (isCurrentPage) viewModel.ensureLoaded()
    }

    var showAddDevice by rememberSaveable { mutableStateOf(false) }
    var menuDeviceId by remember { mutableStateOf<String?>(null) }
    var renameDeviceId by remember { mutableStateOf<String?>(null) }
    var deleteDeviceId by remember { mutableStateOf<String?>(null) }

    val menuDevice = state.devices.firstOrNull { it.id == menuDeviceId }
    val renameDevice = state.devices.firstOrNull { it.id == renameDeviceId }
    val deleteDevice = state.devices.firstOrNull { it.id == deleteDeviceId }

    val deleteTitle = if (deleteDevice?.shared == true) {
        stringResource(R.string.device_leave_share)
    } else {
        stringResource(R.string.device_delete)
    }
    val cancelLabel = stringResource(R.string.cancel)
    val deleteLabel = stringResource(R.string.delete)
    val deleteDialog = rememberConfirmDialog(
        onConfirm = {
            deleteDevice?.let { viewModel.deleteDevice(it.id) }
            deleteDeviceId = null
        },
        onDismiss = { deleteDeviceId = null },
    )
    val deleteContent = deleteDevice?.let {
        if (it.shared) {
            stringResource(R.string.device_share_leave_confirm)
        } else {
            stringResource(
                R.string.device_delete_confirm,
                it.agentName.ifBlank { it.name },
            )
        }
    }
    LaunchedEffect(deleteDevice) {
        if (deleteContent != null) {
            deleteDialog.showConfirm(
                title = deleteTitle,
                content = deleteContent,
                confirm = deleteLabel,
                dismiss = cancelLabel,
            )
        }
    }

    val errorTitle = stringResource(R.string.refresh_failed)
    val errorDialog = rememberConfirmDialog(onConfirm = viewModel::dismissError)
    LaunchedEffect(state.error) {
        state.error?.let { error ->
            errorDialog.showConfirm(
                title = errorTitle,
                content = error,
                confirm = cancelLabel,
            )
        }
    }

    when (LocalUiMode.current) {
        UiMode.Miuix -> DevicesMiuix(
            state = state,
            bottomInnerPadding = bottomInnerPadding,
            onRefresh = viewModel::refresh,
            onAddDevice = { showAddDevice = true },
            onOpenDevice = { deviceId ->
                state.devices.firstOrNull { it.id == deviceId }?.let(onOpenDevice)
            },
            onLongPressDevice = { menuDeviceId = it.id },
            onMoveDevice = viewModel::moveDevice,
        )

        UiMode.Material -> DevicesMaterial(
            state = state,
            bottomInnerPadding = bottomInnerPadding,
            onRefresh = viewModel::refresh,
            onAddDevice = { showAddDevice = true },
            onOpenDevice = { deviceId ->
                state.devices.firstOrNull { it.id == deviceId }?.let(onOpenDevice)
            },
            onLongPressDevice = { menuDeviceId = it.id },
            onMoveDevice = viewModel::moveDevice,
        )
    }

    menuDevice?.let { device ->
        DeviceActionSheet(
            device = device,
            onDismiss = { menuDeviceId = null },
            onRename = {
                menuDeviceId = null
                renameDeviceId = device.id
            },
            onShare = {
                menuDeviceId = null
                viewModel.createShare(device.id)
            },
            onDelete = {
                menuDeviceId = null
                deleteDeviceId = device.id
            },
        )
    }

    state.createdShare?.let { share ->
        DeviceShareLinkSheet(
            share = share,
            onDismiss = viewModel::dismissCreatedShare,
        )
    }

    renameDevice?.let { device ->
        RenameDeviceDialog(
            device = device,
            saving = state.saving,
            onDismiss = { renameDeviceId = null },
            onConfirm = { name ->
                viewModel.renameDevice(device.id, name, device.agentId) { ok ->
                    if (ok) renameDeviceId = null
                }
            },
        )
    }

    if (showAddDevice) {
        AddDeviceSheet(
            pairing = state.pairing,
            pairingError = state.pairingError,
            onDismiss = { showAddDevice = false },
            onTouchAgent = viewModel::touchPairing,
            onPair = { sessionId, code, secret, deviceName ->
                viewModel.pairDevice(sessionId, code, secret, deviceName) {
                    showAddDevice = false
                }
            },
            onApproveLogin = viewModel::approveQrLogin,
        )
    }
}

internal fun Device.displayAgentName(): String = agentName.ifBlank { name }
