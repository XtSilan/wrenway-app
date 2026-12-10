package com.wrenway.feature.auth

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    var emailCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }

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
            Spacer(Modifier.height(64.dp))
            Image(
                painter = painterResource(R.drawable.wren_logo),
                contentDescription = null,
                modifier = Modifier.size(72.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Wrenway",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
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
            Spacer(Modifier.height(32.dp))

            AnimatedContent(
                targetState = state.mode,
                transitionSpec = {
                    (slideInVertically { height -> height / 3 } + fadeIn(tween(240)))
                        .togetherWith(slideOutVertically { height -> -height / 3 } + fadeOut(tween(160)))
                        .using(SizeTransform(clip = false))
                },
                label = "auth-mode",
            ) { mode ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            when (mode) {
                                AuthMode.LOGIN -> LoginFormMiuix(
                                    state = state,
                                    email = email,
                                    onEmailChange = { email = it },
                                    password = password,
                                    onPasswordChange = { password = it },
                                    onLogin = { actions.onLogin(email, password) },
                                )

                                AuthMode.REGISTER -> RegisterFormMiuix(
                                    state = state,
                                    requireEmailVerify = requireEmailVerify,
                                    username = username,
                                    onUsernameChange = { username = it },
                                    email = email,
                                    onEmailChange = { email = it },
                                    emailCode = emailCode,
                                    onEmailCodeChange = { emailCode = it },
                                    onSendCode = { actions.onSendCode(email, "register") },
                                    onRefreshCodeStatus = actions.onRefreshCodeStatus,
                                    onRegister = { registerEmail, registerPassword, registerUsername, registerCode ->
                                        actions.onRegister(
                                            registerEmail,
                                            registerPassword,
                                            registerUsername,
                                            registerCode,
                                        )
                                    },
                                )

                                AuthMode.FORGOT -> ForgotFormMiuix(
                                    state = state,
                                    email = email,
                                    onEmailChange = { email = it },
                                    emailCode = emailCode,
                                    onEmailCodeChange = { emailCode = it },
                                    newPassword = newPassword,
                                    onNewPasswordChange = { newPassword = it },
                                    onSendCode = { actions.onSendCode(email, "reset_password") },
                                    onReset = { actions.onResetPassword(email, emailCode, newPassword) },
                                )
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

                    Spacer(Modifier.height(20.dp))
                    if (mode == AuthMode.LOGIN) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.login_forgot),
                                fontSize = 14.sp,
                                color = colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { actions.onModeChange(AuthMode.FORGOT) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                            if (state.registrationEnabled) {
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .size(3.dp)
                                        .background(
                                            colorScheme.onSurfaceVariantSummary.copy(alpha = 0.5f),
                                            CircleShape,
                                        ),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.login_register),
                                    fontSize = 14.sp,
                                    color = colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { actions.onModeChange(AuthMode.REGISTER) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.login_back),
                            fontSize = 14.sp,
                            color = colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { actions.onModeChange(AuthMode.LOGIN) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun LoginFormMiuix(
    state: LoginUiState,
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    onLogin: () -> Unit,
) {
    TextField(
        value = email,
        onValueChange = onEmailChange,
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.login_email),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
    )
    TextField(
        value = password,
        onValueChange = onPasswordChange,
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.login_password),
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )
    Button(
        onClick = onLogin,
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

@Composable
private fun RegisterFormMiuix(
    state: LoginUiState,
    requireEmailVerify: Boolean,
    email: String,
    onEmailChange: (String) -> Unit,
    username: String,
    onUsernameChange: (String) -> Unit,
    emailCode: String,
    onEmailCodeChange: (String) -> Unit,
    onSendCode: () -> Unit,
    onRefreshCodeStatus: (String) -> Unit,
    onRegister: (String, String, String, String) -> Unit,
) {
    var step by remember { mutableIntStateOf(1) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var passwordMismatch by remember { mutableStateOf(false) }
    var stepError by remember { mutableStateOf<String?>(null) }

    val usernameInvalid = stringResource(R.string.register_username_invalid)
    val emailInvalid = stringResource(R.string.register_email_invalid)
    val codeRequired = stringResource(R.string.register_code_required)

    // The server cooldown is re-fetched on every resume, so leaving the app for
    // a while cannot restart or skip the countdown.
    LifecycleResumeEffect(Unit) {
        if (requireEmailVerify && email.isNotBlank()) {
            onRefreshCodeStatus(email)
        }
        onPauseOrDispose { }
    }

    if (step == 1) {
        TextField(
            value = username,
            onValueChange = {
                onUsernameChange(it)
                stepError = null
            },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.register_username),
            singleLine = true,
        )
        TextField(
            value = email,
            onValueChange = {
                onEmailChange(it)
                stepError = null
            },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.login_email),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
        )
        if (requireEmailVerify) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextField(
                    value = emailCode,
                    onValueChange = {
                        onEmailCodeChange(it)
                        stepError = null
                    },
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.register_email_code),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                TextButton(
                    text = when {
                        state.sendingCode -> stringResource(R.string.loading)
                        state.codeCooldownSeconds > 0 ->
                            stringResource(R.string.register_resend_in, state.codeCooldownSeconds)
                        else -> stringResource(R.string.register_get_code)
                    },
                    onClick = {
                        if (!email.contains("@") || !email.contains(".")) {
                            stepError = emailInvalid
                        } else if (state.codeCanSend && state.codeCooldownSeconds <= 0) {
                            stepError = null
                            onSendCode()
                        }
                    },
                    enabled = !state.sendingCode &&
                        state.codeCanSend &&
                        state.codeCooldownSeconds <= 0 &&
                        email.isNotBlank(),
                )
            }
            state.codeStatusMessage?.let {
                Text(
                    text = it,
                    fontSize = 12.sp,
                    color = colorScheme.error,
                )
            }
        }
        stepError?.let {
            Text(
                text = it,
                fontSize = 12.sp,
                color = colorScheme.error,
            )
        }
        Button(
            onClick = {
                stepError = when {
                    username.trim().length !in 3..32 -> usernameInvalid
                    !email.contains("@") || !email.contains(".") -> emailInvalid
                    requireEmailVerify && emailCode.isBlank() -> codeRequired
                    else -> null
                }
                if (stepError == null) {
                    step = 2
                }
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColorsPrimary(),
        ) {
            Text(text = stringResource(R.string.register_next))
        }
    } else {
        Text(
            text = stringResource(R.string.register_set_password),
            modifier = Modifier.fillMaxWidth(),
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onBackground,
        )
        TextField(
            value = password,
            onValueChange = {
                password = it
                passwordMismatch = false
            },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.login_password),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        TextField(
            value = confirmPassword,
            onValueChange = {
                confirmPassword = it
                passwordMismatch = false
            },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(R.string.register_password_confirm),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        )
        if (passwordMismatch) {
            Text(
                text = stringResource(R.string.register_password_mismatch),
                fontSize = 12.sp,
                color = colorScheme.error,
            )
        }
        Button(
            onClick = {
                if (password.isEmpty() || confirmPassword.isEmpty() || password != confirmPassword) {
                    passwordMismatch = true
                } else {
                    passwordMismatch = false
                    onRegister(email, password, username, emailCode)
                }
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
        Text(
            text = stringResource(R.string.register_previous),
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    step = 1
                    passwordMismatch = false
                }
                .padding(vertical = 6.dp),
            fontSize = 14.sp,
            color = colorScheme.primary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ForgotFormMiuix(
    state: LoginUiState,
    email: String,
    onEmailChange: (String) -> Unit,
    emailCode: String,
    onEmailCodeChange: (String) -> Unit,
    newPassword: String,
    onNewPasswordChange: (String) -> Unit,
    onSendCode: () -> Unit,
    onReset: () -> Unit,
) {
    TextField(
        value = email,
        onValueChange = onEmailChange,
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.login_email),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextField(
            value = emailCode,
            onValueChange = onEmailCodeChange,
            modifier = Modifier.weight(1f),
            label = stringResource(R.string.forgot_code),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        )
        TextButton(
            text = if (state.sendingCode) stringResource(R.string.loading)
            else stringResource(R.string.send_code),
            onClick = onSendCode,
            enabled = !state.sendingCode,
        )
    }
    TextField(
        value = newPassword,
        onValueChange = onNewPasswordChange,
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(R.string.forgot_new_password),
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )
    Button(
        onClick = onReset,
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
