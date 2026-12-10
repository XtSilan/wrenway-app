package com.wrenway.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wrenway.core.auth.CaptchaChallenge
import com.wrenway.core.auth.CaptchaRetry
import com.wrenway.core.data.WrenwayGraph
import com.wrenway.core.network.CaptchaPayload
import com.wrenway.core.network.EmailCodeStatusResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LoginViewModel : ViewModel() {
    private val auth = WrenwayGraph.container.authManager
    private val captchaCoordinator = WrenwayGraph.container.captchaCoordinator
    private val captchaRetry = CaptchaRetry(captchaCoordinator) {
        runCatching { auth.captchaConfig() }.getOrNull()
    }
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    /** Animates the server-provided cooldown; never the source of truth. */
    private var cooldownJob: Job? = null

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

    fun login(identifier: String, password: String, onSuccess: () -> Unit) {
        if (_uiState.value.loading) return
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null, info = null) }
            try {
                captchaRetry.run { captcha ->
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
        emailCode: String,
        onSuccess: () -> Unit,
    ) {
        if (_uiState.value.loading) return
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null, info = null) }
            try {
                captchaRetry.run { captcha ->
                    auth.register(
                        email = email,
                        password = password,
                        username = username.takeIf { it.isNotBlank() },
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
        if (purpose == "register" && (!_uiState.value.codeCanSend || _uiState.value.codeCooldownSeconds > 0)) {
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(sendingCode = true, error = null, info = null) }
            try {
                val result = captchaRetry.run { captcha ->
                    auth.sendEmailCode(email, purpose, captcha)
                }
                val seconds = result.remainingSeconds.takeIf { it > 0 } ?: result.cooldownSeconds
                _uiState.update { it.copy(sendingCode = false, info = "验证码已发送") }
                startCooldown(seconds)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(sendingCode = false, error = error.message ?: "验证码发送失败")
                }
                // The 429 response carries the remaining server cooldown. Pull
                // the status again so a backgrounded app cannot reset it.
                if (purpose == "register") {
                    runCatching { auth.emailCodeStatus(email, purpose) }
                        .getOrNull()
                        ?.let(::applyCodeStatus)
                }
            }
        }
    }

    /**
     * Called on ON_RESUME. The server owns the cooldown, so returning from the
     * home screen (or recreating the activity) restores the remaining time
     * instead of starting a fresh local countdown.
     */
    fun refreshEmailCodeStatus(email: String) {
        if (email.isBlank()) return
        viewModelScope.launch {
            runCatching { auth.emailCodeStatus(email, "register") }
                .getOrNull()
                ?.let(::applyCodeStatus)
        }
    }

    private fun applyCodeStatus(status: EmailCodeStatusResponse) {
        val message = when (status.reason) {
            "rate_limited", "disabled" -> status.message.takeIf { it.isNotBlank() }
            else -> null
        }
        _uiState.update {
            it.copy(
                codeCooldownSeconds = status.remainingSeconds.coerceAtLeast(0),
                codeCanSend = status.canSend,
                codeStatusMessage = message,
            )
        }
        if (status.remainingSeconds > 0) {
            startCooldown(status.remainingSeconds, message)
        }
    }

    private fun startCooldown(seconds: Int, message: String? = null) {
        cooldownJob?.cancel()
        if (seconds <= 0) {
            _uiState.update {
                it.copy(codeCooldownSeconds = 0, codeCanSend = true, codeStatusMessage = message)
            }
            return
        }
        cooldownJob = viewModelScope.launch {
            var remaining = seconds
            _uiState.update {
                it.copy(
                    codeCooldownSeconds = remaining,
                    codeCanSend = false,
                    codeStatusMessage = message,
                )
            }
            while (remaining > 0 && isActive) {
                delay(1_000)
                remaining -= 1
                _uiState.update {
                    it.copy(
                        codeCooldownSeconds = remaining.coerceAtLeast(0),
                        codeCanSend = remaining <= 0,
                    )
                }
            }
            _uiState.update {
                it.copy(
                    codeCooldownSeconds = 0,
                    codeCanSend = true,
                    codeStatusMessage = null,
                )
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
                resetPasswordWithFreshCaptcha(
                    retry = captchaRetry,
                    email = email,
                    code = code,
                    newPassword = newPassword,
                    verify = auth::verifyResetCode,
                    reset = auth::resetPassword,
                )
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

/**
 * Verifying the code and resetting the password are two separate server calls.
 * Each Geetest payload is single-use (the server rejects replayed lot numbers),
 * so both steps must obtain their own challenge.
 */
internal suspend fun resetPasswordWithFreshCaptcha(
    retry: CaptchaRetry,
    email: String,
    code: String,
    newPassword: String,
    verify: suspend (String, String, CaptchaPayload?) -> String,
    reset: suspend (String, String, String, CaptchaPayload?) -> Unit,
) {
    val token = retry.run { captcha -> verify(email, code, captcha) }
    retry.run { captcha -> reset(email, token, newPassword, captcha) }
}
