package com.wrenway.feature.devices

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.TextButton as MiuixTextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.window.WindowBottomSheet

private enum class AddDeviceStep {
    BROWSE,
    CODE,
    NAME,
    PROCESSING,
    QR_LOGIN,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDeviceSheet(
    pairing: Boolean,
    pairingError: String?,
    onDismiss: () -> Unit,
    onTouchAgent: (String) -> Unit,
    onPair: (sessionId: String, code: String?, secret: String?, deviceName: String?) -> Unit,
    onApproveLogin: (sessionId: String, secret: String, onDone: (String?) -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val discovery = remember { AgentDiscoveryClient() }
    var step by remember { mutableStateOf(AddDeviceStep.BROWSE) }
    var agents by remember { mutableStateOf(emptyList<DiscoveredAgent>()) }
    var selected by remember { mutableStateOf<DiscoveredAgent?>(null) }
    var code by remember { mutableStateOf("") }
    var deviceName by remember { mutableStateOf("") }
    var qrFlow by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var qrLoginDone by remember { mutableStateOf(false) }
    var qrLoginError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        discovery.listen().collect { agents = it }
    }

    val scanOptions = remember {
        ScanOptions()
            .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            .setPrompt("扫描 Wrenway 二维码")
            .setBeepEnabled(false)
            .setOrientationLocked(true)
            .setCaptureActivity(PortraitCaptureActivity::class.java)
    }
    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val payload = result.contents
        if (payload.isNullOrBlank()) {
            localError = context.getString(R.string.invalid_qr)
            return@rememberLauncherForActivityResult
        }
        val parsed = parsePairingPayload(payload)
        if (parsed == null) {
            val login = parseLoginPayload(payload)
            if (login == null) {
                localError = context.getString(R.string.invalid_qr)
                return@rememberLauncherForActivityResult
            }
            localError = null
            qrLoginDone = false
            qrLoginError = null
            step = AddDeviceStep.QR_LOGIN
            onApproveLogin(login.first, login.second) { error ->
                if (error == null) qrLoginDone = true else qrLoginError = error
            }
            return@rememberLauncherForActivityResult
        }
        localError = null
        qrFlow = true
        step = AddDeviceStep.PROCESSING
        onTouchAgent(parsed.first)
        onPair(parsed.first, null, parsed.second, null)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            scanLauncher.launch(scanOptions)
        } else {
            localError = context.getString(R.string.camera_permission_required)
        }
    }
    fun startScan() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            scanLauncher.launch(scanOptions)
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val content: @Composable () -> Unit = {
        AddDeviceContent(
            step = step,
            agents = agents,
            selected = selected,
            code = code,
            deviceName = deviceName,
            pairing = pairing,
            pairingError = pairingError,
            localError = localError,
            qrFlow = qrFlow,
            qrLoginDone = qrLoginDone,
            qrLoginError = qrLoginError,
            onCodeChange = { value -> code = value.filter { it.isDigit() }.take(6) },
            onNameChange = { deviceName = it },
            onSelectAgent = { agent ->
                selected = agent
                code = ""
                deviceName = agent.name
                step = AddDeviceStep.CODE
                onTouchAgent(agent.sessionId)
            },
            onNext = { step = AddDeviceStep.NAME },
            onBack = { step = AddDeviceStep.BROWSE },
            onClose = onDismiss,
            onCreate = {
                val agent = selected
                if (agent != null) {
                    step = AddDeviceStep.PROCESSING
                    onPair(agent.sessionId, code, null, deviceName.ifBlank { agent.name })
                }
            },
            onScan = ::startScan,
            onRetry = {
                localError = null
                qrFlow = false
                step = AddDeviceStep.BROWSE
            },
        )
    }

    when (LocalUiMode.current) {
        UiMode.Miuix -> WindowBottomSheet(
            show = true,
            onDismissRequest = onDismiss,
            insideMargin = androidx.compose.ui.unit.DpSize(20.dp, 20.dp),
        ) {
            content()
        }

        UiMode.Material -> {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
                content()
            }
        }
    }
}

@Composable
private fun AddDeviceContent(
    step: AddDeviceStep,
    agents: List<DiscoveredAgent>,
    selected: DiscoveredAgent?,
    code: String,
    deviceName: String,
    pairing: Boolean,
    pairingError: String?,
    localError: String?,
    qrFlow: Boolean,
    qrLoginDone: Boolean,
    qrLoginError: String?,
    onCodeChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onSelectAgent: (DiscoveredAgent) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onCreate: () -> Unit,
    onScan: () -> Unit,
    onRetry: () -> Unit,
) {
    when (LocalUiMode.current) {
        UiMode.Miuix -> AddDeviceMiuix(
            step, agents, selected, code, deviceName, pairing, pairingError, localError,
            qrFlow, qrLoginDone, qrLoginError, onCodeChange, onNameChange, onSelectAgent,
            onNext, onBack, onClose, onCreate, onScan, onRetry,
        )

        UiMode.Material -> AddDeviceMaterial(
            step, agents, selected, code, deviceName, pairing, pairingError, localError,
            qrFlow, qrLoginDone, qrLoginError, onCodeChange, onNameChange, onSelectAgent,
            onNext, onBack, onClose, onCreate, onScan, onRetry,
        )
    }
}

@Composable
private fun AddDeviceMiuix(
    step: AddDeviceStep,
    agents: List<DiscoveredAgent>,
    selected: DiscoveredAgent?,
    code: String,
    deviceName: String,
    pairing: Boolean,
    pairingError: String?,
    localError: String?,
    qrFlow: Boolean,
    qrLoginDone: Boolean,
    qrLoginError: String?,
    onCodeChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onSelectAgent: (DiscoveredAgent) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onCreate: () -> Unit,
    onScan: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        when (step) {
            AddDeviceStep.BROWSE -> {
                MiuixText(
                    text = stringResource(R.string.add_device),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                MiuixText(
                    text = stringResource(R.string.add_device_hint),
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(12.dp))
                if (!localError.isNullOrBlank()) {
                    ErrorText(localError)
                }
                MiuixText(
                    text = stringResource(R.string.discovered_devices),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                if (agents.isEmpty()) {
                    MiuixText(
                        text = stringResource(R.string.no_devices_found),
                        fontSize = 12.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(vertical = 18.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(agents, key = { it.sessionId }) { agent ->
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable { onSelectAgent(agent) },
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    MiuixText(
                                        text = agent.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = colorScheme.onSurface,
                                    )
                                    MiuixText(
                                        text = "${agent.platform} · ${agent.agentVersion}",
                                        fontSize = 11.sp,
                                        color = colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onScan,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    MiuixText(stringResource(R.string.scan_qr))
                }
            }

            AddDeviceStep.CODE -> {
                StepTitle(
                    title = stringResource(R.string.pairing_code),
                    subtitle = selected?.name.orEmpty(),
                    onBack = onBack,
                    onClose = onClose,
                )
                Spacer(Modifier.height(16.dp))
                TextField(
                    value = code,
                    onValueChange = onCodeChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.pairing_code),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(Modifier.height(8.dp))
                MiuixText(
                    text = stringResource(R.string.pairing_code_hint),
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onNext,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = code.length == 6,
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    MiuixText(stringResource(R.string.next))
                }
            }

            AddDeviceStep.NAME -> {
                StepTitle(
                    title = stringResource(R.string.agent_name),
                    subtitle = stringResource(R.string.add_device_hint),
                    onBack = onBack,
                    onClose = onClose,
                )
                Spacer(Modifier.height(16.dp))
                TextField(
                    value = deviceName,
                    onValueChange = onNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.agent_name),
                    singleLine = true,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onCreate,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = deviceName.isNotBlank(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    MiuixText(stringResource(R.string.finish_create))
                }
            }

            AddDeviceStep.PROCESSING -> {
                ProcessingContent(
                    title = if (qrFlow) stringResource(R.string.scan_qr)
                    else stringResource(R.string.pairing),
                    error = pairingError ?: localError,
                    onRetry = onRetry,
                    pairing = pairing,
                )
            }

            AddDeviceStep.QR_LOGIN -> {
                QrLoginContent(
                    done = qrLoginDone,
                    error = qrLoginError,
                    onClose = onClose,
                    onRetry = onRetry,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun AddDeviceMaterial(
    step: AddDeviceStep,
    agents: List<DiscoveredAgent>,
    selected: DiscoveredAgent?,
    code: String,
    deviceName: String,
    pairing: Boolean,
    pairingError: String?,
    localError: String?,
    qrFlow: Boolean,
    qrLoginDone: Boolean,
    qrLoginError: String?,
    onCodeChange: (String) -> Unit,
    onNameChange: (String) -> Unit,
    onSelectAgent: (DiscoveredAgent) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onCreate: () -> Unit,
    onScan: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        when (step) {
            AddDeviceStep.BROWSE -> {
                Text(
                    text = stringResource(R.string.add_device),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.add_device_hint),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                if (!localError.isNullOrBlank()) {
                    MaterialErrorText(localError)
                }
                if (agents.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_devices_found),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 18.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(agents, key = { it.sessionId }) { agent ->
                            androidx.compose.material3.Card(
                                modifier = Modifier.fillMaxWidth().clickable { onSelectAgent(agent) },
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                                    Text(agent.name, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    Text(
                                        "${agent.platform} · ${agent.agentVersion}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                androidx.compose.material3.Button(
                    onClick = onScan,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.scan_qr))
                }
            }

            AddDeviceStep.CODE -> {
                MaterialStepTitle(
                    title = stringResource(R.string.pairing_code),
                    subtitle = selected?.name.orEmpty(),
                    onBack = onBack,
                    onClose = onClose,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = onCodeChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.pairing_code)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.pairing_code_hint),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                androidx.compose.material3.Button(
                    onClick = onNext,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = code.length == 6,
                ) {
                    Text(stringResource(R.string.next))
                }
            }

            AddDeviceStep.NAME -> {
                MaterialStepTitle(
                    title = stringResource(R.string.agent_name),
                    subtitle = stringResource(R.string.add_device_hint),
                    onBack = onBack,
                    onClose = onClose,
                )
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = deviceName,
                    onValueChange = onNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.agent_name)) },
                    singleLine = true,
                )
                Spacer(Modifier.height(16.dp))
                androidx.compose.material3.Button(
                    onClick = onCreate,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = deviceName.isNotBlank(),
                ) {
                    Text(stringResource(R.string.finish_create))
                }
            }

            AddDeviceStep.PROCESSING -> {
                ProcessingContent(
                    title = if (qrFlow) stringResource(R.string.scan_qr)
                    else stringResource(R.string.pairing),
                    error = pairingError ?: localError,
                    onRetry = onRetry,
                    pairing = pairing,
                )
            }

            AddDeviceStep.QR_LOGIN -> {
                QrLoginContent(
                    done = qrLoginDone,
                    error = qrLoginError,
                    onClose = onClose,
                    onRetry = onRetry,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StepTitle(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        MiuixTextButton(text = "←", onClick = onBack)
        Column(modifier = Modifier.weight(1f)) {
            MiuixText(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
            )
            MiuixText(
                text = subtitle,
                fontSize = 11.sp,
                color = colorScheme.onSurfaceVariantSummary,
            )
        }
        MiuixTextButton(text = stringResource(R.string.cancel), onClick = onClose)
    }
}

@Composable
private fun MaterialStepTitle(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    onClose: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack) { Text("←") }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) }
    }
}

@Composable
private fun ProcessingContent(
    title: String,
    error: String?,
    onRetry: () -> Unit,
    pairing: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(16.dp))
        if (!error.isNullOrBlank()) {
            if (LocalUiMode.current == UiMode.Miuix) ErrorText(error) else MaterialErrorText(error)
            Spacer(Modifier.height(16.dp))
            if (LocalUiMode.current == UiMode.Miuix) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) {
                    MiuixText(stringResource(R.string.retry))
                }
            } else {
                androidx.compose.material3.Button(
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.retry))
                }
            }
        } else {
            if (LocalUiMode.current == UiMode.Miuix) {
                InfiniteProgressIndicator(color = colorScheme.primary)
            } else {
                androidx.compose.material3.CircularProgressIndicator()
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (LocalUiMode.current == UiMode.Miuix) colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.add_device_hint),
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                color = if (LocalUiMode.current == UiMode.Miuix) colorScheme.onSurfaceVariantSummary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun QrLoginContent(
    done: Boolean,
    error: String?,
    onClose: () -> Unit,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(16.dp))
        when {
            !error.isNullOrBlank() -> {
                if (LocalUiMode.current == UiMode.Miuix) ErrorText(error) else MaterialErrorText(error)
                Spacer(Modifier.height(16.dp))
                if (LocalUiMode.current == UiMode.Miuix) {
                    Button(
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        MiuixText(stringResource(R.string.retry))
                    }
                } else {
                    androidx.compose.material3.Button(
                        onClick = onRetry,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.retry))
                    }
                }
            }

            done -> {
                Text(
                    text = stringResource(R.string.qr_login_done),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(16.dp))
                if (LocalUiMode.current == UiMode.Miuix) {
                    Button(
                        onClick = onClose,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColorsPrimary(),
                    ) {
                        MiuixText(stringResource(R.string.done))
                    }
                } else {
                    androidx.compose.material3.Button(
                        onClick = onClose,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.done))
                    }
                }
            }

            else -> {
                if (LocalUiMode.current == UiMode.Miuix) {
                    InfiniteProgressIndicator(color = colorScheme.primary)
                } else {
                    androidx.compose.material3.CircularProgressIndicator()
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.qr_login_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.qr_login_waiting),
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun ErrorText(message: String) {
    MiuixText(
        text = message,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        fontSize = 11.sp,
        color = colorScheme.error,
    )
}

@Composable
private fun MaterialErrorText(message: String) {
    Text(
        text = message,
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.error,
    )
}
