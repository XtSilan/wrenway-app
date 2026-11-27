package com.wrenway.feature.auth

import androidx.compose.runtime.Immutable
import com.wrenway.core.network.AuthRuntimeDto

enum class AuthMode {
    LOGIN,
    REGISTER,
    FORGOT,
}

@Immutable
data class LoginUiState(
    val mode: AuthMode = AuthMode.LOGIN,
    val loading: Boolean = false,
    val sendingCode: Boolean = false,
    val runtime: AuthRuntimeDto? = null,
    val runtimeLoaded: Boolean = false,
    val registrationEnabled: Boolean = false,
    val error: String? = null,
    val info: String? = null,
)
