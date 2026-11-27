package com.wrenway.feature.devices

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.wrenway.core.model.Device
import com.wrenway.core.model.DeviceStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun rememberDeviceIcon(device: Device): Bitmap? {
    val context = LocalContext.current
    val asset = DeviceIcons.assetFor(device)
    val sizePx = with(LocalDensity.current) { 30.dp.roundToPx() }
    val bitmap by produceState<Bitmap?>(null, asset, sizePx) {
        value = withContext(Dispatchers.IO) {
            DeviceIcons.load(context, asset, sizePx)
        }
    }
    return bitmap
}

@Composable
fun deviceStatusLabel(status: DeviceStatus): String = stringResource(
    when (status) {
        DeviceStatus.ONLINE -> R.string.device_online
        DeviceStatus.OFFLINE -> R.string.device_offline
        DeviceStatus.ERROR -> R.string.device_error
        DeviceStatus.CONNECTING -> R.string.device_connecting
    },
)

@Composable
fun devicePrimaryName(device: Device): String =
    device.agentName.ifBlank { stringResource(R.string.device_unnamed_agent) }

@Composable
fun deviceSecondaryName(device: Device): String =
    device.name.ifBlank { stringResource(R.string.device_unnamed) }

@Composable
fun DeviceIcon(bitmap: Bitmap?, tint: androidx.compose.ui.graphics.Color?, modifier: Modifier = Modifier) {
    if (bitmap == null) return
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        modifier = modifier,
        colorFilter = tint?.let { ColorFilter.tint(it) },
    )
}
