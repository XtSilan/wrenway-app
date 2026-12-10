package com.wrenway.core.auth

import com.wrenway.core.network.ApiException
import com.wrenway.core.network.AuthRefreshRequest
import com.wrenway.core.network.AuthRuntimeDto
import com.wrenway.core.network.AuthSessionResponse
import com.wrenway.core.network.CaptchaConfigDto
import com.wrenway.core.network.CaptchaPayload
import com.wrenway.core.network.EmailCodeRequest
import com.wrenway.core.network.EmailCodeSendResponse
import com.wrenway.core.network.EmailCodeStatusResponse
import com.wrenway.core.network.EmailRequest
import com.wrenway.core.network.LoginRequest
import com.wrenway.core.network.LogoutRequest
import com.wrenway.core.network.PasswordResetRequest
import com.wrenway.core.network.RegisterRequest
import com.wrenway.core.network.TokenProvider
import com.wrenway.core.network.VerifyResetCodeRequest
import com.wrenway.core.network.WrenwayApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.runBlocking

class AuthManager(
    private val tokenStore: TokenStore,
    private val publicApi: WrenwayApi,
) : TokenProvider {

    private val _unauthorizedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val unauthorizedEvents: SharedFlow<Unit> = _unauthorizedEvents.asSharedFlow()

    fun hasSession(): Boolean = tokenStore.load() != null

    suspend fun logout() {
        val session = tokenStore.load()
        tokenStore.clear()
        val refresh = session?.refreshToken
        if (!refresh.isNullOrBlank()) {
            runCatching { publicApi.authLogout(LogoutRequest(refresh)) }
        }
    }

    override fun accessToken(): String? = tokenStore.load()?.accessToken

    override fun onUnauthorized() {
        val hadSession = tokenStore.load() != null
        tokenStore.clear()
        if (hadSession) {
            _unauthorizedEvents.tryEmit(Unit)
        }
    }

    private val refreshLock = Any()

    @Volatile
    private var refreshRejected = false

    override fun refreshRejected(): Boolean = refreshRejected

    override fun refreshTokenBlocking(staleAccessToken: String?): String? = synchronized(refreshLock) {
        val session = tokenStore.load() ?: return@synchronized null
        if (!staleAccessToken.isNullOrBlank() && session.accessToken != staleAccessToken) {
            return@synchronized session.accessToken
        }
        val refreshToken = session.refreshToken ?: return@synchronized null
        runBlocking {
            try {
                val response = publicApi.authRefresh(AuthRefreshRequest(refreshToken))
                if (!response.error.isNullOrBlank() || response.accessToken.isBlank()) {
                    refreshRejected = true
                    return@runBlocking null
                }
                val updated = session.copy(
                    accessToken = response.accessToken,
                    refreshToken = response.refreshToken ?: refreshToken,
                    expiresAtEpochSeconds = now() + (response.expiresIn ?: 3600L),
                )
                tokenStore.save(updated)
                refreshRejected = false
                response.accessToken
            } catch (error: ApiException) {
                refreshRejected = error.statusCode == 401 || error.statusCode == 400
                null
            } catch (error: Exception) {
                refreshRejected = false
                null
            }
        }
    }

    suspend fun login(
        identifier: String,
        password: String,
        captcha: CaptchaPayload? = null,
    ): AuthSession {
        val response = publicApi.authLogin(
            LoginRequest(email = identifier.trim(), password = password, captcha = captcha),
        )
        return saveResponse(response)
    }

    suspend fun register(
        email: String,
        password: String,
        username: String? = null,
        phone: String? = null,
        emailCode: String? = null,
        captcha: CaptchaPayload? = null,
    ): AuthSession {
        val response = publicApi.authRegister(
            RegisterRequest(
                email = email.trim(),
                password = password,
                username = username?.trim()?.takeIf { it.isNotBlank() },
                phone = phone?.trim()?.takeIf { it.isNotBlank() },
                emailCode = emailCode?.trim()?.takeIf { it.isNotBlank() },
                captcha = captcha,
            ),
        )
        return saveResponse(response)
    }

    suspend fun runtime(): AuthRuntimeDto = publicApi.authRuntime()

    suspend fun captchaConfig(): CaptchaConfigDto = publicApi.captchaConfig()

    suspend fun sendEmailCode(
        email: String,
        purpose: String,
        captcha: CaptchaPayload? = null,
    ): EmailCodeSendResponse =
        publicApi.sendEmailCode(EmailCodeRequest(email.trim(), purpose, captcha))

    suspend fun emailCodeStatus(email: String, purpose: String): EmailCodeStatusResponse =
        publicApi.emailCodeStatus(email, purpose)

    suspend fun requestPasswordReset(email: String, captcha: CaptchaPayload? = null) {
        publicApi.forgotPassword(EmailRequest(email.trim(), captcha))
    }

    suspend fun verifyResetCode(
        email: String,
        code: String,
        captcha: CaptchaPayload? = null,
    ): String {
        val response = publicApi.verifyResetCode(
            VerifyResetCodeRequest(email.trim(), code.trim(), captcha),
        )
        if (response.resetToken.isBlank()) {
            throw IllegalStateException("验证响应缺少 reset_token")
        }
        return response.resetToken
    }

    suspend fun resetPassword(
        email: String,
        resetToken: String,
        newPassword: String,
        captcha: CaptchaPayload? = null,
    ) {
        publicApi.resetPassword(
            PasswordResetRequest(
                email = email.trim(),
                resetToken = resetToken,
                newPassword = newPassword,
                captcha = captcha,
            ),
        )
    }

    private fun saveResponse(response: AuthSessionResponse): AuthSession {
        if (response.accessToken.isBlank()) {
            throw IllegalStateException("登录响应缺少 access_token")
        }
        val session = AuthSession(
            accessToken = response.accessToken,
            refreshToken = response.refreshToken,
            expiresAtEpochSeconds = now() + (response.expiresIn ?: 3600L),
            user = null,
        )
        tokenStore.save(session)
        return session
    }

    private fun now(): Long = System.currentTimeMillis() / 1000L
}
