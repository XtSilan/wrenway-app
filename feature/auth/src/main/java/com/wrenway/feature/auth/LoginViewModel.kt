package com.wrenway.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wrenway.core.data.WrenwayGraph
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LoginViewModel : ViewModel() {
    private val auth = WrenwayGraph.container.authManager
    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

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
                auth.login(identifier, password)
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
                auth.register(
                    email = email,
                    password = password,
                    username = username.takeIf { it.isNotBlank() },
                    phone = phone.takeIf { it.isNotBlank() },
                    emailCode = emailCode.takeIf { it.isNotBlank() },
                )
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
                auth.sendEmailCode(email, purpose)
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
                val token = auth.verifyResetCode(email, code)
                auth.resetPassword(email, token, newPassword)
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
