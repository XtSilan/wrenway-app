package com.wrenway.feature.devices

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import com.wrenway.core.model.DeviceShare
import top.yukonga.miuix.kmp.basic.Button as MiuixButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceShareLinkSheet(share: DeviceShare, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val copied = stringResource(R.string.copied)
    var copiedNow by remember { mutableStateOf(false) }
    val copy = {
        if (share.url.isNotBlank()) {
            clipboard.setText(AnnotatedString(share.url))
            copiedNow = true
        }
    }
    when (LocalUiMode.current) {
        UiMode.Miuix -> WindowBottomSheet(
            show = true,
            title = stringResource(R.string.device_share_link_title),
            onDismissRequest = onDismiss,
            insideMargin = DpSize(20.dp, 20.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MiuixText(
                    text = stringResource(R.string.device_share_link_hint),
                    fontSize = 13.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
                Card {
                    MiuixText(
                        text = share.url,
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        fontSize = 12.sp,
                        color = colorScheme.onSurface,
                    )
                }
                MiuixButton(
                    onClick = copy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    MiuixText(stringResource(R.string.device_share_link_copy))
                }
                if (copiedNow) {
                    MiuixText(
                        text = copied,
                        fontSize = 11.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                    )
                }
                Spacer(Modifier.height(20.dp))
            }
        }

        UiMode.Material -> {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = stringResource(R.string.device_share_link_title),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.device_share_link_hint),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = share.url,
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Button(onClick = copy, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.device_share_link_copy))
                    }
                    if (copiedNow) {
                        Text(
                            text = copied,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
