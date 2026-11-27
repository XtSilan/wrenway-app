package com.wrenway.feature.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.core.model.Device
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.overlay.OverlayDialog

@Composable
fun RenameDeviceDialog(
    device: Device,
    saving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var name by remember(device.id) { mutableStateOf(device.agentName) }
    val cancelLabel = stringResource(R.string.cancel)
    val saveLabel = stringResource(R.string.save)

    when (LocalUiMode.current) {
        UiMode.Miuix -> {
            OverlayDialog(
                show = true,
                title = stringResource(R.string.device_rename),
                onDismissRequest = onDismiss,
                content = {
                    TextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        maxLines = 1,
                    )
                    Row(horizontalArrangement = Arrangement.SpaceBetween) {
                        MiuixTextButton(
                            text = cancelLabel,
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(20.dp))
                        MiuixTextButton(
                            text = saveLabel,
                            onClick = { if (name.isNotBlank() && !saving) onConfirm(name.trim()) },
                            modifier = Modifier.weight(1f),
                            enabled = name.isNotBlank() && !saving,
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                },
            )
        }

        UiMode.Material -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.device_rename)) },
                text = {
                    Column {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(stringResource(R.string.agent_name)) },
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = { if (name.isNotBlank() && !saving) onConfirm(name.trim()) },
                        enabled = name.isNotBlank() && !saving,
                    ) {
                        Text(saveLabel)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) { Text(cancelLabel) }
                },
            )
        }
    }
}
