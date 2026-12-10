package com.wrenway.feature.auth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wrenway.core.designsystem.LocalUiMode
import com.wrenway.core.designsystem.UiMode

data class LoginActions(
    val onModeChange: (AuthMode) -> Unit,
    val onLogin: (String, String) -> Unit,
    val onRegister: (String, String, String, String) -> Unit,
    val onSendCode: (String, String) -> Unit,
    val onRefreshCodeStatus: (String) -> Unit,
    val onResetPassword: (String, String, String) -> Unit,
)

@Composable
fun LoginScreen(onLoggedIn: () -> Unit) {
    val viewModel = viewModel<LoginViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val challenge by viewModel.captchaChallenge.collectAsStateWithLifecycle()
    val actions = LoginActions(
        onModeChange = viewModel::setMode,
        onLogin = { email, password -> viewModel.login(email, password, onLoggedIn) },
        onRegister = { email, password, username, code ->
            viewModel.register(email, password, username, code, onLoggedIn)
        },
        onSendCode = viewModel::sendEmailCode,
        onRefreshCodeStatus = viewModel::refreshEmailCodeStatus,
        onResetPassword = { email, code, newPassword ->
            viewModel.resetPassword(email, code, newPassword) {}
        },
    )
    when (LocalUiMode.current) {
        UiMode.Miuix -> LoginMiuix(state, actions)
        UiMode.Material -> LoginMaterial(state, actions)
    }
    challenge?.let {
        CaptchaDialog(challenge = it, onResult = viewModel::completeCaptcha)
    }
}
