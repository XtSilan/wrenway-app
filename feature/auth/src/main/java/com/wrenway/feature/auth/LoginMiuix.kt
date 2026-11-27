package com.wrenway.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wrenway.core.designsystem.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@Composable
fun LoginMiuix(state: LoginUiState, actions: LoginActions) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var emailCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }

    val registrationFields = state.runtime?.registrationFields
    val requireEmailVerify = state.runtime?.requireEmailVerify == true

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colorScheme.background)
            .windowInsetsPadding(WindowInsets.systemBars),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(56.dp))
            Image(
                painter = painterResource(R.drawable.wren_logo),
                contentDescription = null,
                modifier = Modifier.size(88.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Wrenway",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = when (state.mode) {
                    AuthMode.LOGIN -> stringResource(R.string.login_subtitle)
                    AuthMode.REGISTER -> stringResource(R.string.register_subtitle)
                    AuthMode.FORGOT -> stringResource(R.string.forgot_subtitle)
                },
                fontSize = 13.sp,
                color = colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextField(
                        value = email,
                        onValueChange = { email = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = stringResource(R.string.login_email),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    )
                    when (state.mode) {
                        AuthMode.LOGIN -> {
                            TextField(
                                value = password,
                                onValueChange = { password = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = stringResource(R.string.login_password),
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            )
                            Button(
                                onClick = { actions.onLogin(email, password) },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !state.loading,
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) {
                                Text(
                                    text = if (state.loading) stringResource(R.string.loading)
                                    else stringResource(R.string.login_button),
                                )
                            }
                        }

                        AuthMode.REGISTER -> {
                            TextField(
                                value = password,
                                onValueChange = { password = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = stringResource(R.string.login_password),
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            )
                            if (registrationFields?.displayName == true) {
                                TextField(
                                    value = displayName,
                                    onValueChange = { displayName = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = stringResource(R.string.register_display_name),
                                    singleLine = true,
                                )
                            }
                            if (registrationFields?.username == true) {
                                TextField(
                                    value = username,
                                    onValueChange = { username = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = stringResource(R.string.register_username),
                                    singleLine = true,
                                )
                            }
                            if (registrationFields?.phone == true) {
                                TextField(
                                    value = phone,
                                    onValueChange = { phone = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = stringResource(R.string.register_phone),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                )
                            }
                            if (requireEmailVerify) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextField(
                                        value = emailCode,
                                        onValueChange = { emailCode = it },
                                        modifier = Modifier.weight(1f),
                                        label = stringResource(R.string.register_email_code),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    )
                                    TextButton(
                                        text = if (state.sendingCode) stringResource(R.string.loading)
                                        else stringResource(R.string.send_code),
                                        onClick = { actions.onSendCode(email, "register") },
                                        enabled = !state.sendingCode,
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    actions.onRegister(email, password, username, phone, displayName, emailCode)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !state.loading,
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) {
                                Text(
                                    text = if (state.loading) stringResource(R.string.loading)
                                    else stringResource(R.string.register_button),
                                )
                            }
                        }

                        AuthMode.FORGOT -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextField(
                                    value = emailCode,
                                    onValueChange = { emailCode = it },
                                    modifier = Modifier.weight(1f),
                                    label = stringResource(R.string.forgot_code),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                )
                                TextButton(
                                    text = if (state.sendingCode) stringResource(R.string.loading)
                                    else stringResource(R.string.send_code),
                                    onClick = { actions.onSendCode(email, "reset_password") },
                                    enabled = !state.sendingCode,
                                )
                            }
                            TextField(
                                value = newPassword,
                                onValueChange = { newPassword = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = stringResource(R.string.forgot_new_password),
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            )
                            Button(
                                onClick = { actions.onResetPassword(email, emailCode, newPassword) },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !state.loading,
                                colors = ButtonDefaults.buttonColorsPrimary(),
                            ) {
                                Text(
                                    text = if (state.loading) stringResource(R.string.loading)
                                    else stringResource(R.string.forgot_button),
                                )
                            }
                        }
                    }

                    state.error?.let {
                        Text(
                            text = it,
                            fontSize = 12.sp,
                            color = colorScheme.error,
                        )
                    }
                    state.info?.let {
                        Text(
                            text = it,
                            fontSize = 12.sp,
                            color = colorScheme.primary,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            if (state.mode == AuthMode.LOGIN) {
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.registrationEnabled) {
                        TextButton(
                            text = stringResource(R.string.login_register),
                            onClick = { actions.onModeChange(AuthMode.REGISTER) },
                        )
                    }
                    TextButton(
                        text = stringResource(R.string.login_forgot),
                        onClick = { actions.onModeChange(AuthMode.FORGOT) },
                    )
                }
            } else {
                TextButton(
                    text = stringResource(R.string.login_back),
                    onClick = { actions.onModeChange(AuthMode.LOGIN) },
                )
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}
