package com.wrenway.feature.devices

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.wrenway.core.designsystem.theme.isInDarkTheme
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

/** Light plate behind the black Linux penguin so it stays visible on dark cards. */
val DeviceIconPlateLight = Color(0xFFF7F7F7)

/** 45-degree corner ribbon shown on devices another account shared with the user. */
@Composable
fun SharedRibbon(modifier: Modifier = Modifier) {
    val miuix = LocalUiMode.current == UiMode.Miuix
    val background = if (miuix) MiuixTheme.colorScheme.primary else MaterialTheme.colorScheme.primary
    val foreground = if (miuix) MiuixTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimary
    Box(
        modifier = modifier
            .size(width = 112.dp, height = 28.dp)
            .rotate(45f)
            .background(background, RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = stringResource(R.string.device_shared_badge),
            style = TextStyle(
                color = foreground,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            ),
        )
    }
}

@Composable
fun DeviceCardIcon(device: Device, bitmap: Bitmap?, modifier: Modifier = Modifier) {
    if (isInDarkTheme() && DeviceIcons.isLinux(device)) {
        Box(
            modifier = modifier
                .size(38.dp)
                .background(DeviceIconPlateLight, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            DeviceIcon(bitmap = bitmap, tint = null, modifier = Modifier.size(26.dp))
        }
    } else {
        DeviceIcon(bitmap = bitmap, tint = null, modifier = modifier.size(30.dp))
    }
}
