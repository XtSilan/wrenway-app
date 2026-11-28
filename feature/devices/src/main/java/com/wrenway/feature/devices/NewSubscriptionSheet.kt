package com.wrenway.feature.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Download
import top.yukonga.miuix.kmp.icon.extended.UploadCloud
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowListPopup

private enum class TrafficMode {
    UNLIMITED,
    CUSTOM,
}

private enum class TrafficUnit(val multiplier: Long) {
    GB(1024L * 1024L * 1024L),
    MB(1024L * 1024L),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewSubscriptionSheet(
    deviceId: String,
    creating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (deviceId: String, name: String, trafficLimitBytes: Long?, uploadMbps: Long, downloadMbps: Long) -> Unit,
) {
    val defaultName = stringResource(R.string.default_subscription_name)
    var name by remember { mutableStateOf(defaultName) }
    var trafficMode by remember { mutableStateOf(TrafficMode.UNLIMITED) }
    var customValue by remember { mutableStateOf("") }
    var customUnit by remember { mutableStateOf(TrafficUnit.GB) }
    var upload by remember { mutableStateOf("") }
    var download by remember { mutableStateOf("") }

    val customValid = trafficMode != TrafficMode.CUSTOM ||
        (customValue.toLongOrNull()?.let { it > 0 } == true)
    val canCreate = name.isNotBlank() && !creating && customValid

    fun submit() {
        if (!canCreate) return
        val limit = when (trafficMode) {
            TrafficMode.UNLIMITED -> null
            TrafficMode.CUSTOM -> customValue.toLongOrNull()?.times(customUnit.multiplier)
        }
        onCreate(
            deviceId,
            name.trim(),
            limit,
            upload.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
            download.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
        )
    }

    val content: @Composable () -> Unit = {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (LocalUiMode.current) {
                UiMode.Miuix -> {
                    TextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = stringResource(R.string.subscription_name),
                        singleLine = true,
                    )
                    MiuixText(
                        text = stringResource(R.string.traffic_limit),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurfaceVariantSummary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrafficMode.entries.forEach { mode ->
                            val label = stringResource(
                                when (mode) {
                                    TrafficMode.UNLIMITED -> R.string.unlimited
                                    TrafficMode.CUSTOM -> R.string.custom
                                },
                            )
                            if (trafficMode == mode) {
                                Button(onClick = { trafficMode = mode }, colors = ButtonDefaults.buttonColorsPrimary()) {
                                    MiuixText(label)
                                }
                            } else {
                                Button(onClick = { trafficMode = mode }) {
                                    MiuixText(label)
                                }
                            }
                        }
                    }
                    if (trafficMode == TrafficMode.CUSTOM) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            TextField(
                                value = customValue,
                                onValueChange = { value ->
                                    customValue = value.filter { it.isDigit() }.take(6)
                                },
                                modifier = Modifier.weight(1f),
                                label = stringResource(R.string.traffic_limit),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                            UnitSelectorMiuix(unit = customUnit, onSelect = { customUnit = it })
                        }
                    }
                    SpeedLimitCardMiuix(
                        title = stringResource(R.string.download_limit),
                        value = download,
                        onValueChange = { download = it.filter { c -> c.isDigit() }.take(5) },
                        icon = MiuixIcons.Download,
                        tint = UsageDownloadColor,
                    )
                    SpeedLimitCardMiuix(
                        title = stringResource(R.string.upload_limit),
                        value = upload,
                        onValueChange = { upload = it.filter { c -> c.isDigit() }.take(5) },
                        icon = MiuixIcons.UploadCloud,
                        tint = UsageUploadColor,
                    )
                    Button(
                        onClick = { submit() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = canCreate,
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        MiuixText(
                            if (creating) stringResource(R.string.creating)
                            else stringResource(R.string.create_subscription),
                        )
                    }
                }

                UiMode.Material -> {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.subscription_name)) },
                        singleLine = true,
                    )
                    Text(
                        text = stringResource(R.string.traffic_limit),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrafficMode.entries.forEach { mode ->
                            val label = stringResource(
                                when (mode) {
                                    TrafficMode.UNLIMITED -> R.string.unlimited
                                    TrafficMode.CUSTOM -> R.string.custom
                                },
                            )
                            FilterChip(
                                selected = trafficMode == mode,
                                onClick = { trafficMode = mode },
                                label = { Text(label) },
                            )
                        }
                    }
                    if (trafficMode == TrafficMode.CUSTOM) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            OutlinedTextField(
                                value = customValue,
                                onValueChange = { value ->
                                    customValue = value.filter { it.isDigit() }.take(6)
                                },
                                modifier = Modifier.weight(1f),
                                label = { Text(stringResource(R.string.traffic_limit)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                            UnitSelectorMaterial(unit = customUnit, onSelect = { customUnit = it })
                        }
                    }
                    SpeedLimitCardMaterial(
                        title = stringResource(R.string.download_limit),
                        value = download,
                        onValueChange = { download = it.filter { c -> c.isDigit() }.take(5) },
                        icon = Icons.Rounded.Download,
                        tint = UsageDownloadColor,
                    )
                    SpeedLimitCardMaterial(
                        title = stringResource(R.string.upload_limit),
                        value = upload,
                        onValueChange = { upload = it.filter { c -> c.isDigit() }.take(5) },
                        icon = Icons.Rounded.Upload,
                        tint = UsageUploadColor,
                    )
                    androidx.compose.material3.Button(
                        onClick = { submit() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = canCreate,
                    ) {
                        Text(
                            if (creating) stringResource(R.string.creating)
                            else stringResource(R.string.create_subscription),
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    when (LocalUiMode.current) {
        UiMode.Miuix -> WindowBottomSheet(
            show = true,
            title = stringResource(R.string.add_subscription),
            onDismissRequest = { if (!creating) onDismiss() },
        ) {
            content()
        }

        UiMode.Material -> {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { if (!creating) onDismiss() },
                sheetState = sheetState,
            ) {
                content()
            }
        }
    }
}

@Composable
private fun UnitSelectorMiuix(unit: TrafficUnit, onSelect: (TrafficUnit) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(
            text = unit.name,
            onClick = { expanded = true },
            colors = ButtonDefaults.textButtonColorsPrimary(),
        )
        WindowListPopup(
            show = expanded,
            onDismissRequest = { expanded = false },
            enableWindowDim = false,
        ) {
            ListPopupColumn {
                TrafficUnit.entries.forEachIndexed { index, option ->
                    com.wrenway.core.designsystem.component.miuix.DropdownItem(
                        text = option.name,
                        optionSize = TrafficUnit.entries.size,
                        index = index,
                    ) {
                        onSelect(option)
                        expanded = false
                    }
                }
            }
        }
    }
}

@Composable
private fun UnitSelectorMaterial(unit: TrafficUnit, onSelect: (TrafficUnit) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) {
            Text(unit.name)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            TrafficUnit.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.name) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun SpeedLimitCardMiuix(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixIcon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                MiuixText(
                    text = title,
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier.weight(1f),
                        label = "0",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Spacer(Modifier.width(8.dp))
                    MiuixText(
                        text = "Mbps",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.height(2.dp))
                MiuixText(
                    text = stringResource(R.string.no_speed_limit),
                    fontSize = 10.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun SpeedLimitCardMaterial(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
) {
    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth(),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    suffix = { Text("Mbps") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.no_speed_limit),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
