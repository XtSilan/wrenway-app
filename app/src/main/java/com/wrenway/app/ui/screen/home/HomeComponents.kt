package com.wrenway.app.ui.screen.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wrenway.app.R
import com.wrenway.core.model.Device
import com.wrenway.core.model.DeviceStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

internal val TrafficUploadColor = Color(0xFF3B82F6)
internal val TrafficDownloadColor = Color(0xFFF97316)

internal data class UpdateNoticeUi(
    val message: String,
    val actionText: String?,
    val action: (() -> Unit)?,
)

@Composable
internal fun rememberUpdateNotice(state: HomeUiState, actions: HomeActions): UpdateNoticeUi? {
    val update = state.updateState
    if (!update.visible) return null

    val release = update.release
    val error = update.error
    val percent = if (update.totalBytes > 0) {
        ((update.downloadedBytes * 100) / update.totalBytes).toInt().coerceIn(0, 100)
    } else {
        0
    }

    return when {
        update.downloading -> UpdateNoticeUi(
            message = stringResource(R.string.home_update_downloading, percent),
            actionText = null,
            action = null,
        )

        update.downloaded -> UpdateNoticeUi(
            message = stringResource(R.string.home_update_downloaded),
            actionText = stringResource(R.string.home_install_action),
            action = actions.onInstallUpdate,
        )

        update.paused -> UpdateNoticeUi(
            message = stringResource(R.string.home_update_paused, percent),
            actionText = stringResource(R.string.home_update_action),
            action = actions.onStartUpdate,
        )

        release != null -> UpdateNoticeUi(
            message = stringResource(
                R.string.home_update_available,
                release.versionName.ifBlank { release.versionCode.toString() },
            ),
            actionText = stringResource(R.string.home_update_action),
            action = actions.onStartUpdate,
        )

        error != null -> UpdateNoticeUi(
            message = stringResource(R.string.home_update_failed, error),
            actionText = stringResource(R.string.home_retry_action),
            action = actions.onRetryUpdate,
        )

        else -> null
    }
}

@Composable
internal fun AutoDismissNotice(state: HomeUiState, actions: HomeActions) {
    val notice = state.notice ?: return
    LaunchedEffect(notice.id) {
        delay(5_000)
        actions.onDismissNotice(notice.id)
    }
}

@Composable
internal fun connectTitle(state: HomeUiState): String = when {
    state.connected || state.connecting ->
        state.selectedDevice?.let { it.agentName.ifBlank { it.name } }
            ?: stringResource(R.string.home_connect_connected)
    else -> stringResource(R.string.home_connect_disconnected)
}

internal data class ConnectSubtitleParts(
    val protocol: String?,
    val text: String,
)

@Composable
internal fun connectSubtitleParts(state: HomeUiState): ConnectSubtitleParts = when {
    state.connected -> ConnectSubtitleParts(
        protocol = state.activeTransport.ifBlank { "AUTO" },
        text = formatDuration(state.connectedSeconds),
    )
    state.connecting -> ConnectSubtitleParts(null, stringResource(R.string.home_connect_connecting))
    else -> ConnectSubtitleParts(null, stringResource(R.string.home_connect_click))
}

internal fun formatDuration(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, secs)
}

internal fun formatBytes(bytes: Long): String {
    val value = bytes.coerceAtLeast(0)
    val gb = 1024.0 * 1024.0 * 1024.0
    val mb = 1024.0 * 1024.0
    val kb = 1024.0

    return when {
        value >= gb -> String.format(Locale.US, "%.2f GB", value / gb)
        value >= mb -> String.format(Locale.US, "%.1f MB", value / mb)
        value >= kb -> String.format(Locale.US, "%.1f KB", value / kb)
        else -> "$value B"
    }
}

internal fun formatSpeed(bytesPerSecond: Long): String = "${formatBytes(bytesPerSecond)}/s"

internal fun countryFlag(countryCode: String): String {
    val code = countryCode.trim().uppercase(Locale.US)
    if (code.length != 2 || code.any { it !in 'A'..'Z' }) return "🌐"

    val first = 0x1F1E6 + (code[0] - 'A')
    val second = 0x1F1E6 + (code[1] - 'A')
    return String(Character.toChars(first)) + String(Character.toChars(second))
}

@Composable
internal fun deviceStatusText(device: Device): String = when (device.status) {
    DeviceStatus.ONLINE -> stringResource(R.string.home_device_online)
    DeviceStatus.OFFLINE -> stringResource(R.string.home_device_offline)
    DeviceStatus.ERROR -> stringResource(R.string.home_device_error)
    DeviceStatus.CONNECTING -> stringResource(R.string.home_device_pending)
}

/**
 * Horizontal swipe-to-dismiss container. Dragging right past the threshold with a short
 * pause removes the content and lets the list below animate back into place.
 */
@Composable
internal fun SwipeDismissBox(
    onDismiss: () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val offsetX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val threshold = with(density) { 96.dp.toPx() }
    val dismissWidth = with(density) { 480.dp.toPx() }

    Box(
        modifier = Modifier.pointerInput(onDismiss) {
            detectHorizontalDragGestures(
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    scope.launch {
                        offsetX.snapTo((offsetX.value + dragAmount).coerceAtLeast(0f))
                    }
                },
                onDragEnd = {
                    if (offsetX.value > threshold) {
                        onDismiss()
                        scope.launch { offsetX.animateTo(dismissWidth, tween(160)) }
                    } else {
                        scope.launch { offsetX.animateTo(0f, spring()) }
                    }
                },
                onDragCancel = {
                    scope.launch { offsetX.animateTo(0f, spring()) }
                },
            )
        }
    ) {
        content(
            Modifier.offset { IntOffset(offsetX.value.roundToInt(), 0) },
        )
    }
}
