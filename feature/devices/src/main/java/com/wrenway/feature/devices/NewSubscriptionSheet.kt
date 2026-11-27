package com.wrenway.feature.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet

private enum class TrafficMode {
    UNLIMITED,
    GB100,
    CUSTOM,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    var customGb by remember { mutableStateOf("") }
    var upload by remember { mutableStateOf("0") }
    var download by remember { mutableStateOf("0") }

    val customValid = trafficMode != TrafficMode.CUSTOM ||
        (customGb.toLongOrNull()?.let { it > 0 } == true)
    val canCreate = name.isNotBlank() && !creating && customValid

    fun submit() {
        if (!canCreate) return
        val limit = when (trafficMode) {
            TrafficMode.UNLIMITED -> null
            TrafficMode.GB100 -> 100L * 1024L * 1024L * 1024L
            TrafficMode.CUSTOM -> customGb.toLongOrNull()?.times(1024L * 1024L * 1024L)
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
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            when (LocalUiMode.current) {
                UiMode.Miuix -> {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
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
                                color = colorScheme.onSurfaceVariantSummary,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                NaturalPillMiuix(
                                    text = stringResource(R.string.unlimited),
                                    selected = trafficMode == TrafficMode.UNLIMITED,
                                    onClick = { trafficMode = TrafficMode.UNLIMITED },
                                )
                                NaturalPillMiuix(
                                    text = stringResource(R.string.traffic_gb, "100"),
                                    selected = trafficMode == TrafficMode.GB100,
                                    onClick = { trafficMode = TrafficMode.GB100 },
                                )
                                NaturalPillMiuix(
                                    text = stringResource(R.string.custom),
                                    selected = trafficMode == TrafficMode.CUSTOM,
                                    onClick = { trafficMode = TrafficMode.CUSTOM },
                                )
                            }
                            if (trafficMode == TrafficMode.CUSTOM) {
                                TextField(
                                    value = customGb,
                                    onValueChange = { value ->
                                        customGb = value.filter { it.isDigit() }.take(6)
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = stringResource(R.string.traffic_custom_gb),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                TextField(
                                    value = upload,
                                    onValueChange = { value ->
                                        upload = value.filter { it.isDigit() }.take(5)
                                    },
                                    modifier = Modifier.weight(1f),
                                    label = stringResource(R.string.upload_limit),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                )
                                TextField(
                                    value = download,
                                    onValueChange = { value ->
                                        download = value.filter { it.isDigit() }.take(5)
                                    },
                                    modifier = Modifier.weight(1f),
                                    label = stringResource(R.string.download_limit),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                )
                            }
                            MiuixText(
                                text = stringResource(R.string.no_speed_limit),
                                fontSize = 10.sp,
                                color = colorScheme.onSurfaceVariantSummary,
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
                    }
                }

                UiMode.Material -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.add_subscription),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                        )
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = trafficMode == TrafficMode.UNLIMITED,
                                onClick = { trafficMode = TrafficMode.UNLIMITED },
                                label = { Text(stringResource(R.string.unlimited)) },
                            )
                            FilterChip(
                                selected = trafficMode == TrafficMode.GB100,
                                onClick = { trafficMode = TrafficMode.GB100 },
                                label = { Text(stringResource(R.string.traffic_gb, "100")) },
                            )
                            FilterChip(
                                selected = trafficMode == TrafficMode.CUSTOM,
                                onClick = { trafficMode = TrafficMode.CUSTOM },
                                label = { Text(stringResource(R.string.custom)) },
                            )
                        }
                        if (trafficMode == TrafficMode.CUSTOM) {
                            OutlinedTextField(
                                value = customGb,
                                onValueChange = { value ->
                                    customGb = value.filter { it.isDigit() }.take(6)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.traffic_custom_gb)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = upload,
                                onValueChange = { value ->
                                    upload = value.filter { it.isDigit() }.take(5)
                                },
                                modifier = Modifier.weight(1f),
                                label = { Text(stringResource(R.string.upload_limit)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                            OutlinedTextField(
                                value = download,
                                onValueChange = { value ->
                                    download = value.filter { it.isDigit() }.take(5)
                                },
                                modifier = Modifier.weight(1f),
                                label = { Text(stringResource(R.string.download_limit)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                        }
                        Text(
                            text = stringResource(R.string.no_speed_limit),
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            }
            Spacer(Modifier.height(24.dp))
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
private fun NaturalPillMiuix(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    if (selected) {
        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) {
            MiuixText(text)
        }
    } else {
        Button(onClick = onClick) {
            MiuixText(text)
        }
    }
}
