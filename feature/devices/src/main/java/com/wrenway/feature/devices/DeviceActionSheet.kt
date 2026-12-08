package com.wrenway.feature.devices

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete as MaterialDelete
import androidx.compose.material.icons.rounded.Edit as MaterialEdit
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.core.designsystem.component.miuix.effect.BgEffectBackground
import com.wrenway.core.model.Device
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Edit
import top.yukonga.miuix.kmp.icon.extended.Share
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceActionSheet(
    device: Device,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    when (LocalUiMode.current) {
        UiMode.Miuix -> {
            WindowBottomSheet(
                show = true,
                onDismissRequest = onDismiss,
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    if (!device.shared) {
                        ArrowPreference(
                            title = stringResource(R.string.device_rename),
                            startAction = {
                                MiuixIcon(
                                    imageVector = MiuixIcons.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 12.dp),
                                    tint = colorScheme.onSurface,
                                )
                            },
                            onClick = onRename,
                        )
                        ArrowPreference(
                            title = stringResource(R.string.device_share),
                            startAction = {
                                MiuixIcon(
                                    imageVector = MiuixIcons.Share,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 12.dp),
                                    tint = colorScheme.onSurface,
                                )
                            },
                            onClick = onShare,
                        )
                    }
                    ArrowPreference(
                        title = stringResource(
                            if (device.shared) R.string.device_leave_share else R.string.device_delete,
                        ),
                        titleColor = top.yukonga.miuix.kmp.basic.BasicComponentDefaults.titleColor(
                            color = colorScheme.error,
                        ),
                        startAction = {
                            MiuixIcon(
                                imageVector = MiuixIcons.Delete,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 12.dp),
                                tint = colorScheme.error,
                            )
                        },
                        onClick = onDelete,
                    )
                }
            }
        }

        UiMode.Material -> {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
                Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                    if (!device.shared) {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.device_rename)) },
                            leadingContent = { Icon(Icons.Rounded.MaterialEdit, contentDescription = null) },
                            modifier = Modifier.clickable(onClick = onRename),
                        )
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.device_share)) },
                            leadingContent = {
                                Icon(Icons.Rounded.Share, contentDescription = null)
                            },
                            modifier = Modifier.clickable(onClick = onShare),
                        )
                    }
                    ListItem(
                        headlineContent = {
                            Text(
                                stringResource(
                                    if (device.shared) R.string.device_leave_share else R.string.device_delete,
                                ),
                                color = MaterialTheme.colorScheme.error,
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Rounded.MaterialDelete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                            )
                        },
                        colors = ListItemDefaults.colors(
                            containerColor = Color.Transparent,
                        ),
                        modifier = Modifier.clickable(onClick = onDelete),
                    )
                }
            }
        }
    }
}
