package com.wrenway.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wrenway.core.auth.CaptchaChallenge
import com.wrenway.core.data.WrenwayGraph
import com.wrenway.core.network.ApiException
import com.wrenway.core.network.CaptchaPayload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LoginViewModel : ViewModel() {
    private val auth = WrenwayGraph.container.authManager
    private val captchaCoordinator = WrenwayGraph.container.captchaCoordinator
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    /** Non-null while the Geetest dialog must be shown. */
    val captchaChallenge: StateFlow<CaptchaChallenge?> = captchaCoordinator.challenge

    fun completeCaptcha(payload: CaptchaPayload?) {
        captchaCoordinator.complete(payload)
    }

    init {
        loadRuntime()
    }

    fun loadRuntime() {
        _uiState.update { it.copy(runtimeLoaded = false) }
        viewModelScope.launch {
            val runtime = runCatching { auth.runtime() }.getOrNull()
            _uiState.update {
                it.copy(
                    runtime = runtime,
                    registrationEnabled = runtime?.registrationEnabled ?: false,
                    runtimeLoaded = true,
                )
            }
        }
    }

    fun setMode(mode: AuthMode) {
        _uiState.update { it.copy(mode = mode, error = null, info = null) }
    }

    /**
     * Runs an authentication call and, when the control plane answers 428,
     * shows the Geetest dialog and retries once with the collected payload.
     */
    private suspend fun <T> withCaptchaRetry(block: suspend (CaptchaPayload?) -> T): T {
        return try {
            block(null)
        } catch (error: ApiException) {
            if (!error.captchaRequired) throw error
            val config = runCatching { auth.captchaConfig() }.getOrNull()
            if (config == null || !config.enabled || config.captchaId.isBlank()) {
                throw IllegalStateException("行为验证未配置，请联系管理员")
            }
            val payload = captchaCoordinator.request(error.scene ?: "", config.captchaId)
                ?: throw IllegalStateException("已取消行为验证")
            block(payload)
        }
    }

    fun login(identifier: String, password: String, onSuccess: () -> Unit) {
        if (_uiState.value.loading) return
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null, info = null) }
            try {
                withCaptchaRetry { captcha ->
                    auth.login(identifier, password, captcha)
                }
                _uiState.update { it.copy(loading = false) }
                onSuccess()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(loading = false, error = error.message ?: "登录失败，请检查邮箱和密码")
                }
            }
        }
    }

    fun register(
        email: String,
        password: String,
        username: String,
        phone: String,
        displayName: String,
        emailCode: String,
        onSuccess: () -> Unit,
    ) {
        if (_uiState.value.loading) return
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null, info = null) }
            try {
                withCaptchaRetry { captcha ->
                    auth.register(
                        email = email,
                        password = password,
                        username = username.takeIf { it.isNotBlank() },
                        phone = phone.takeIf { it.isNotBlank() },
                        emailCode = emailCode.takeIf { it.isNotBlank() },
                        captcha = captcha,
                    )
                }
                _uiState.update { it.copy(loading = false) }
                onSuccess()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(loading = false, error = error.message ?: "注册失败，请稍后重试")
                }
            }
        }
    }

    fun sendEmailCode(email: String, purpose: String) {
        if (_uiState.value.sendingCode) return
        viewModelScope.launch {
            _uiState.update { it.copy(sendingCode = true, error = null, info = null) }
            try {
                withCaptchaRetry { captcha ->
                    auth.sendEmailCode(email, purpose, captcha)
                }
                _uiState.update { it.copy(sendingCode = false, info = "验证码已发送") }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(sendingCode = false, error = error.message ?: "验证码发送失败")
                }
            }
        }
    }

    fun resetPassword(
        email: String,
        code: String,
        newPassword: String,
        onSuccess: () -> Unit,
    ) {
        if (_uiState.value.loading) return
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null, info = null) }
            try {
                withCaptchaRetry { captcha ->
                    val token = auth.verifyResetCode(email, code, captcha)
                    auth.resetPassword(email, token, newPassword, captcha)
                }
                _uiState.update {
                    it.copy(
                        loading = false,
                        mode = AuthMode.LOGIN,
                        info = "密码已重置，请重新登录",
                    )
                }
                onSuccess()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(loading = false, error = error.message ?: "密码重置失败")
                }
            }
        }
    }
}
