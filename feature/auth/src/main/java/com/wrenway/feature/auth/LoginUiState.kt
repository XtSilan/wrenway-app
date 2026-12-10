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
    // Server-authoritative email code cooldown. A local ticker only animates
    // this value; every send/resume/reopen resyncs it from the API.
    val codeCooldownSeconds: Int = 0,
    val codeCanSend: Boolean = true,
    val codeStatusMessage: String? = null,
)
