package com.wrenway.feature.devices

import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.core.designsystem.component.miuix.DropdownItem
import com.wrenway.core.model.Subscription
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.Switch as MiuixSwitch
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.Download
import top.yukonga.miuix.kmp.icon.extended.Edit
import top.yukonga.miuix.kmp.icon.extended.ExpandMore
import top.yukonga.miuix.kmp.icon.extended.Home
import top.yukonga.miuix.kmp.icon.extended.Layers
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.icon.extended.UploadCloud
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowListPopup

private enum class TrafficMode { UNLIMITED, PRESET_100GB, CUSTOM }

private enum class TrafficUnit(val multiplier: Long) {
    GB(1024L * 1024L * 1024L),
    MB(1024L * 1024L),
}

private const val PRESET_100GB_BYTES = 100L * 1024L * 1024L * 1024L

private class SubscriptionDraft {
    var name by mutableStateOf("")
    var mode by mutableStateOf(TrafficMode.UNLIMITED)
    var customValue by mutableStateOf("")
    var unit by mutableStateOf(TrafficUnit.GB)
    var upload by mutableStateOf("")
    var download by mutableStateOf("")
    var speedLimitEnabled by mutableStateOf(false)
}

private fun SubscriptionDraft.loadFrom(subscription: Subscription) {
    name = subscription.name
    val limit = subscription.traffic.limitBytes
    when {
        limit == null || limit <= 0L -> mode = TrafficMode.UNLIMITED
        limit == PRESET_100GB_BYTES -> mode = TrafficMode.PRESET_100GB
        else -> {
            mode = TrafficMode.CUSTOM
            if (limit % TrafficUnit.GB.multiplier == 0L) {
                unit = TrafficUnit.GB
                customValue = (limit / TrafficUnit.GB.multiplier).toString()
            } else {
                unit = TrafficUnit.MB
                customValue = (limit / TrafficUnit.MB.multiplier).toString()
            }
        }
    }
    val uploadMbps = (subscription.uploadLimitBps ?: 0L) / 1_000_000L
    val downloadMbps = (subscription.downloadLimitBps ?: 0L) / 1_000_000L
    speedLimitEnabled = uploadMbps > 0L || downloadMbps > 0L
    upload = uploadMbps.takeIf { it > 0L }?.toString().orEmpty()
    download = downloadMbps.takeIf { it > 0L }?.toString().orEmpty()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewSubscriptionSheet(
    deviceId: String,
    editing: Subscription? = null,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        deviceId: String,
        subscriptionId: String?,
        name: String,
        trafficLimitBytes: Long?,
        uploadMbps: Long,
        downloadMbps: Long,
    ) -> Unit,
) {
    val draft = remember(editing?.id) {
        SubscriptionDraft().apply {
            if (editing != null) loadFrom(editing)
        }
    }
    val customValid = draft.mode != TrafficMode.CUSTOM ||
        (draft.customValue.toLongOrNull()?.let { it > 0 } == true)
    val canSubmit = draft.name.isNotBlank() && !saving && customValid

    fun submit() {
        if (!canSubmit) return
        val limit = when (draft.mode) {
            TrafficMode.UNLIMITED -> null
            TrafficMode.PRESET_100GB -> PRESET_100GB_BYTES
            TrafficMode.CUSTOM -> draft.customValue.toLongOrNull()?.times(draft.unit.multiplier)
        }
        val upload = if (!draft.speedLimitEnabled) 0L else draft.upload.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val download = if (!draft.speedLimitEnabled) 0L else draft.download.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        onSubmit(deviceId, editing?.id, draft.name.trim(), limit, upload, download)
    }

    val title = stringResource(
        if (editing != null) R.string.edit_subscription else R.string.add_subscription,
    )
    val submitLabel = when {
        saving -> stringResource(if (editing != null) R.string.saving else R.string.creating)
        editing != null -> stringResource(R.string.save_changes)
        else -> stringResource(R.string.create_subscription)
    }
    when (LocalUiMode.current) {
        UiMode.Miuix -> WindowBottomSheet(
            show = true,
            title = title,
            endAction = {
                MiuixIconButton(onClick = { if (!saving) onDismiss() }) {
                    MiuixIcon(
                        imageVector = MiuixIcons.Close,
                        contentDescription = stringResource(R.string.cancel),
                        tint = colorScheme.onSurfaceVariantSummary,
                    )
                }
            },
            onDismissRequest = { if (!saving) onDismiss() },
        ) {
            SubscriptionContentMiuix(
                draft = draft,
                canCreate = canSubmit,
                submitLabel = submitLabel,
                onDismiss = onDismiss,
                onSubmit = ::submit,
            )
        }

        UiMode.Material -> {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { if (!saving) onDismiss() },
                sheetState = sheetState,
            ) {
                SubscriptionContentMaterial(
                    title = title,
                    draft = draft,
                    canCreate = canSubmit,
                    submitLabel = submitLabel,
                    saving = saving,
                    onDismiss = onDismiss,
                    onSubmit = ::submit,
                )
            }
        }
    }
}

/**
 * Compose dialogs do not resize for the IME by default; without adjustResize the
 * bottom sheet stays behind the keyboard and covers the focused speed field.
 */
@Composable
private fun DialogImeResizeEffect() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        onDispose { }
    }
}

@Composable
private fun SubscriptionContentMiuix(
    draft: SubscriptionDraft,
    canCreate: Boolean,
    submitLabel: String,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val speedRequester = remember { BringIntoViewRequester() }
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .imePadding()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        DialogImeResizeEffect()
        Column {
            SectionLabelMiuix(stringResource(R.string.subscription_name))
            Spacer(Modifier.height(6.dp))
            TextField(
                value = draft.name,
                onValueChange = { draft.name = it },
                modifier = Modifier.fillMaxWidth(),
                label = "",
                singleLine = true,
                leadingIcon = {
                    MiuixIcon(
                        imageVector = MiuixIcons.Home,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(start = 16.dp, end = 8.dp).size(18.dp),
                    )
                },
                trailingIcon = if (draft.name.isNotEmpty()) {
                    {
                        MiuixIcon(
                            imageVector = MiuixIcons.Close,
                            contentDescription = stringResource(R.string.cancel),
                            tint = colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier
                                .padding(end = 16.dp)
                                .size(16.dp)
                                .clickable { draft.name = "" },
                        )
                    }
                } else {
                    null
                },
            )
        }

        Column {
            SectionLabelMiuix(stringResource(R.string.traffic_limit))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TrafficOptionMiuix(
                    selected = draft.mode == TrafficMode.UNLIMITED,
                    label = stringResource(R.string.unlimited),
                    iconText = "∞",
                    modifier = Modifier.weight(1f),
                ) { draft.mode = TrafficMode.UNLIMITED }
                TrafficOptionMiuix(
                    selected = draft.mode == TrafficMode.PRESET_100GB,
                    label = "100 GB",
                    icon = MiuixIcons.Layers,
                    modifier = Modifier.weight(1f),
                ) { draft.mode = TrafficMode.PRESET_100GB }
                TrafficOptionMiuix(
                    selected = draft.mode == TrafficMode.CUSTOM,
                    label = stringResource(R.string.custom),
                    icon = MiuixIcons.Edit,
                    modifier = Modifier.weight(1f),
                ) { draft.mode = TrafficMode.CUSTOM }
            }
            if (draft.mode == TrafficMode.CUSTOM) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextField(
                        value = draft.customValue,
                        onValueChange = { value ->
                            draft.customValue = value.filter { it.isDigit() }.take(6)
                        },
                        modifier = Modifier.weight(1f),
                        label = "",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    UnitSelectorMiuix(
                        unit = draft.unit,
                        onSelect = { draft.unit = it },
                    )
                }
            }
        }

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    MiuixText(
                        text = stringResource(R.string.speed_limit),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    MiuixText(
                        text = stringResource(R.string.speed_limit_summary),
                        fontSize = 11.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.width(12.dp))
                MiuixSwitch(
                    checked = draft.speedLimitEnabled,
                    onCheckedChange = { draft.speedLimitEnabled = it },
                )
            }
            if (draft.speedLimitEnabled) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.bringIntoViewRequester(speedRequester),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SpeedCardMiuix(
                        title = stringResource(R.string.upload_limit),
                        value = draft.upload,
                        onValueChange = { draft.upload = it.filter { char -> char.isDigit() }.take(5) },
                        icon = MiuixIcons.UploadCloud,
                        tint = UsageUploadColor,
                        modifier = Modifier.weight(1f),
                        onFocus = {
                            scope.launch {
                                delay(250)
                                runCatching { speedRequester.bringIntoView() }
                            }
                        },
                    )
                    SpeedCardMiuix(
                        title = stringResource(R.string.download_limit),
                        value = draft.download,
                        onValueChange = { draft.download = it.filter { char -> char.isDigit() }.take(5) },
                        icon = MiuixIcons.Download,
                        tint = UsageDownloadColor,
                        modifier = Modifier.weight(1f),
                        onFocus = {
                            scope.launch {
                                delay(250)
                                runCatching { speedRequester.bringIntoView() }
                            }
                        },
                    )
                }
            }
        }

        Button(
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth(),
            enabled = canCreate,
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) {
            MiuixText(text = submitLabel)
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SectionLabelMiuix(text: String) {
    MiuixText(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = colorScheme.onSurfaceVariantSummary,
    )
}

@Composable
private fun TrafficOptionMiuix(
    selected: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    iconText: String? = null,
    onSelect: () -> Unit,
) {
    Card(
        modifier = modifier
            .height(84.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSelect,
            ),
        colors = CardDefaults.defaultColors(
            if (selected) colorScheme.primary.copy(alpha = 0.12f) else colorScheme.surfaceContainer,
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (iconText != null) {
                    MiuixText(
                        text = iconText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) colorScheme.primary else colorScheme.onSurface,
                    )
                } else if (icon != null) {
                    MiuixIcon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) colorScheme.primary else colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                MiuixText(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (selected) colorScheme.primary else colorScheme.onSurface,
                    maxLines = 1,
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(16.dp)
                        .background(colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    MiuixIcon(
                        imageVector = MiuixIcons.Ok,
                        contentDescription = null,
                        tint = colorScheme.onPrimary,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedCardMiuix(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onFocus: () -> Unit,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.defaultColors(colorScheme.surfaceContainer),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(tint.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    MiuixIcon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                MiuixText(
                    text = title,
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier
                        .weight(1f)
                        .onFocusChanged { if (it.isFocused) onFocus() },
                    label = "0",
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                )
                Spacer(Modifier.width(4.dp))
                MiuixText(
                    text = "Mbps",
                    fontSize = 10.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun UnitSelectorMiuix(unit: TrafficUnit, onSelect: (TrafficUnit) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(colorScheme.surfaceContainer)
                .clickable { expanded = true }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MiuixText(
                text = unit.name,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
            )
            Spacer(Modifier.width(2.dp))
            MiuixIcon(
                imageVector = MiuixIcons.ExpandMore,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(14.dp),
            )
        }
        WindowListPopup(
            show = expanded,
            onDismissRequest = { expanded = false },
            enableWindowDim = false,
        ) {
            ListPopupColumn {
                TrafficUnit.entries.forEachIndexed { index, option ->
                    DropdownItem(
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
private fun SubscriptionContentMaterial(
    title: String,
    draft: SubscriptionDraft,
    canCreate: Boolean,
    submitLabel: String,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val speedRequester = remember { BringIntoViewRequester() }
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .imePadding()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        DialogImeResizeEffect()
        Box(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                modifier = Modifier.align(Alignment.Center),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            androidx.compose.material3.IconButton(
                onClick = { if (!saving) onDismiss() },
                modifier = Modifier.align(Alignment.CenterEnd),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cancel),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column {
            SectionLabelMaterial(stringResource(R.string.subscription_name))
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = draft.name,
                onValueChange = { draft.name = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                trailingIcon = if (draft.name.isNotEmpty()) {
                    {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cancel),
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { draft.name = "" },
                        )
                    }
                } else {
                    null
                },
            )
        }

        Column {
            SectionLabelMaterial(stringResource(R.string.traffic_limit))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TrafficOptionMaterial(
                    selected = draft.mode == TrafficMode.UNLIMITED,
                    label = stringResource(R.string.unlimited),
                    iconText = "∞",
                    modifier = Modifier.weight(1f),
                ) { draft.mode = TrafficMode.UNLIMITED }
                TrafficOptionMaterial(
                    selected = draft.mode == TrafficMode.PRESET_100GB,
                    label = "100 GB",
                    icon = Icons.Rounded.Layers,
                    modifier = Modifier.weight(1f),
                ) { draft.mode = TrafficMode.PRESET_100GB }
                TrafficOptionMaterial(
                    selected = draft.mode == TrafficMode.CUSTOM,
                    label = stringResource(R.string.custom),
                    icon = Icons.Rounded.Edit,
                    modifier = Modifier.weight(1f),
                ) { draft.mode = TrafficMode.CUSTOM }
            }
            if (draft.mode == TrafficMode.CUSTOM) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = draft.customValue,
                        onValueChange = { value ->
                            draft.customValue = value.filter { it.isDigit() }.take(6)
                        },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    UnitSelectorMaterial(
                        unit = draft.unit,
                        onSelect = { draft.unit = it },
                    )
                }
            }
        }

        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.speed_limit),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.speed_limit_summary),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = draft.speedLimitEnabled,
                    onCheckedChange = { draft.speedLimitEnabled = it },
                )
            }
            if (draft.speedLimitEnabled) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.bringIntoViewRequester(speedRequester),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SpeedCardMaterial(
                        title = stringResource(R.string.upload_limit),
                        value = draft.upload,
                        onValueChange = { draft.upload = it.filter { char -> char.isDigit() }.take(5) },
                        icon = Icons.Rounded.Upload,
                        tint = UsageUploadColor,
                        modifier = Modifier.weight(1f),
                        onFocus = {
                            scope.launch {
                                delay(250)
                                runCatching { speedRequester.bringIntoView() }
                            }
                        },
                    )
                    SpeedCardMaterial(
                        title = stringResource(R.string.download_limit),
                        value = draft.download,
                        onValueChange = { draft.download = it.filter { char -> char.isDigit() }.take(5) },
                        icon = Icons.Rounded.Download,
                        tint = UsageDownloadColor,
                        modifier = Modifier.weight(1f),
                        onFocus = {
                            scope.launch {
                                delay(250)
                                runCatching { speedRequester.bringIntoView() }
                            }
                        },
                    )
                }
            }
        }

        androidx.compose.material3.Button(
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth(),
            enabled = canCreate,
        ) {
            Text(text = submitLabel)
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SectionLabelMaterial(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TrafficOptionMaterial(
    selected: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    iconText: String? = null,
    onSelect: () -> Unit,
) {
    androidx.compose.material3.Card(
        modifier = modifier
            .height(84.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSelect,
            ),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (iconText != null) {
                    Text(
                        text = iconText,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(16.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeedCardMaterial(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onFocus: () -> Unit,
) {
    androidx.compose.material3.Card(
        modifier = modifier,
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(tint.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = title,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) onFocus() },
                singleLine = true,
                suffix = { Text("Mbps") },
                placeholder = { Text("0") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
        }
    }
}

@Composable
private fun UnitSelectorMaterial(unit: TrafficUnit, onSelect: (TrafficUnit) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        androidx.compose.material3.OutlinedButton(onClick = { expanded = true }) {
            Text(unit.name)
            Icon(
                imageVector = Icons.Rounded.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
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
