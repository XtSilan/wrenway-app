package com.wrenway.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Authenticator
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.Route
import java.io.IOException
import java.net.URLEncoder

interface TokenProvider {
    fun accessToken(): String?
    fun refreshTokenBlocking(staleAccessToken: String? = null): String?

    fun refreshRejected(): Boolean = false
    fun onUnauthorized()
}

object NoopTokenProvider : TokenProvider {
    override fun accessToken(): String? = null
    override fun refreshTokenBlocking(staleAccessToken: String?): String? = null
    override fun onUnauthorized() = Unit
}

class ApiException(
    val statusCode: Int,
    val code: String?,
    message: String,
    val captchaRequired: Boolean = false,
    val scene: String? = null,
) : IOException(message)

private val jsonMediaType = "application/json".toMediaType()

/** Must match the control plane's subscriptionHeaderVersion constant. */
private const val SUBSCRIPTION_VERSION_HEADER = "X-Wrenway-Subscription-Version"

// The control plane treats a missing traffic_limit_bytes as "keep the current
// quota" and an explicit null as "unlimited". The shared encoder drops nulls,
// so PATCH requests need a separate encoder to switch back to an unlimited
// subscription.
private val subscriptionPatchJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = true
}

internal fun encodeSubscriptionPatch(request: UpdateSubscriptionRequest): String =
    subscriptionPatchJson.encodeToString(UpdateSubscriptionRequest.serializer(), request)

class WrenwayApi internal constructor(
    private val baseUrl: String,
    private val client: OkHttpClient,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    suspend fun authRuntime(): AuthRuntimeDto =
        decode(execute("GET", "api/v1/auth/runtime"))

    suspend fun captchaConfig(): CaptchaConfigDto =
        decode(execute("GET", "api/v1/security/captcha/config"))

    suspend fun authLogin(request: LoginRequest): AuthSessionResponse =
        decode(execute("POST", "api/v1/auth/login", encode(request)))

    suspend fun authRegister(request: RegisterRequest): AuthSessionResponse =
        decode(execute("POST", "api/v1/auth/register", encode(request)))

    suspend fun authLogout(request: LogoutRequest) {
        execute("POST", "api/v1/auth/logout", encode(request))
    }

    suspend fun authRefresh(request: AuthRefreshRequest): AuthTokenResponse =
        decode(execute("POST", "api/v1/auth/refresh", encode(request)))

    suspend fun sendEmailCode(request: EmailCodeRequest): EmailCodeSendResponse =
        decode(execute("POST", "api/v1/auth/email-code", encode(request)))

    suspend fun emailCodeStatus(email: String, purpose: String): EmailCodeStatusResponse {
        val encodedEmail = URLEncoder.encode(email.trim(), Charsets.UTF_8.name())
        val encodedPurpose = URLEncoder.encode(purpose, Charsets.UTF_8.name())
        return decode(
            execute(
                "GET",
                "api/v1/auth/email-code/status?email=$encodedEmail&purpose=$encodedPurpose",
            ),
        )
    }

    suspend fun forgotPassword(request: EmailRequest) {
        execute("POST", "api/v1/auth/password/forgot", encode(request))
    }

    suspend fun verifyResetCode(request: VerifyResetCodeRequest): VerifyResetCodeResponse =
        decode(execute("POST", "api/v1/auth/password/verify", encode(request)))

    suspend fun resetPassword(request: PasswordResetRequest) {
        execute("POST", "api/v1/auth/password/reset", encode(request))
    }

    suspend fun me(): MeResponse = decode(execute("GET", "api/v1/me"))

    suspend fun devices(): DevicesResponse = decode(execute("GET", "api/v1/devices"))

    suspend fun updateDevice(id: String, request: UpdateDeviceRequest): DeviceResponse =
        decode(execute("PUT", "api/v1/devices/$id", encode(request)))

    suspend fun deleteDevice(id: String) {
        execute("DELETE", "api/v1/devices/$id")
    }

    suspend fun requestAgentUpdate(id: String) {
        execute("POST", "api/v1/devices/$id/agent/update", "{}")
    }

    suspend fun createTransportLease(
        deviceId: String,
        transport: String,
        clientId: String,
    ): TransportLeaseResponse =
        decode(
            execute(
                "POST",
                "api/v1/devices/$deviceId/transport/lease",
                encode(TransportLeaseRequest(transport, clientId)),
            ),
        )

    suspend fun releaseTransportLease(deviceId: String, clientId: String) {
        val query = if (clientId.isBlank()) {
            ""
        } else {
            "?client_id=" + URLEncoder.encode(clientId, "UTF-8")
        }
        execute("DELETE", "api/v1/devices/$deviceId/transport/lease$query")
    }

    suspend fun allSubscriptions(): SubscriptionsResponse =
        decode(execute("GET", "api/v1/subscriptions"))

    suspend fun trafficHistory(deviceId: String, range: String): TrafficHistoryDto =
        decode(execute("GET", "api/v1/devices/$deviceId/traffic?range=$range"))

    suspend fun subscriptions(deviceId: String): SubscriptionsResponse =
        decode(execute("GET", "api/v1/devices/$deviceId/subscriptions"))

    suspend fun deviceShares(deviceId: String): DeviceSharesResponse =
        decode(execute("GET", "api/v1/devices/$deviceId/shares"))

    suspend fun createDeviceShare(deviceId: String): DeviceShareResponse =
        decode(execute("POST", "api/v1/devices/$deviceId/shares", "{}"))

    suspend fun updateDeviceShare(id: String, status: String): DeviceShareResponse =
        decode(
            execute(
                "PATCH",
                "api/v1/shares/$id",
                encode(UpdateShareStatusRequest(status)),
            ),
        )

    suspend fun deleteDeviceShare(id: String) {
        execute("DELETE", "api/v1/shares/$id")
    }

    suspend fun leaveDeviceShare(id: String) {
        execute("POST", "api/v1/shares/$id/leave", "{}")
    }

    suspend fun createSubscription(
        deviceId: String,
        request: CreateSubscriptionRequest,
    ): CreateSubscriptionResponse =
        decode(execute("POST", "api/v1/devices/$deviceId/subscriptions", encode(request)))

    suspend fun updateSubscription(
        id: String,
        request: UpdateSubscriptionRequest,
    ): CreateSubscriptionResponse =
        decode(execute("PATCH", "api/v1/subscriptions/$id", encodeSubscriptionPatch(request)))

    suspend fun deleteSubscription(id: String) {
        execute("DELETE", "api/v1/subscriptions/$id")
    }

    suspend fun resetSubscriptionUsage(id: String): CreateSubscriptionResponse =
        decode(execute("POST", "api/v1/subscriptions/$id/reset-usage", "{}"))

    suspend fun pairingSession(id: String): PairingSessionResponse =
        decode(execute("GET", "api/v1/pair/sessions/$id"))

    suspend fun touchPairing(id: String): PairingSessionResponse =
        decode(execute("POST", "api/v1/pair/sessions/$id/touch", "{}"))

    suspend fun claimPairing(
        id: String,
        request: PairingClaimRequest,
    ): PairingClaimResponse =
        decode(execute("POST", "api/v1/pair/sessions/$id/claim", encode(request)))

    suspend fun approveQrLogin(id: String, request: QrApproveRequest) {
        execute("POST", "api/v1/qr/sessions/$id/approve", encode(request))
    }

    suspend fun appLatest(): AppReleaseDto = decode(execute("GET", "api/v1/app/latest"))

    /**
     * Downloads a rendered subscription profile together with the relay
     * assignment version the control plane used. The version arrives as a
     * response header so the body stays a plain mihomo YAML document.
     */
    suspend fun downloadProfile(url: String): SubscriptionProfile = withContext(Dispatchers.IO) {
        client.newCall(Request.Builder().url(url).get().build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw response.toApiException(text)
            }
            SubscriptionProfile(
                yaml = text,
                subscriptionVersion = response.header(SUBSCRIPTION_VERSION_HEADER).orEmpty(),
            )
        }
    }

    private suspend fun execute(
        method: String,
        path: String,
        body: String? = null,
    ): String = withContext(Dispatchers.IO) {
        val url = baseUrl.trimEnd('/') + "/" + path.trimStart('/')
        val builder = Request.Builder().url(url)
        when (method) {
            "GET" -> builder.get()
            "DELETE" -> builder.delete()
            "PUT" -> builder.put((body ?: "{}").toRequestBody(jsonMediaType))
            "PATCH" -> builder.patch((body ?: "{}").toRequestBody(jsonMediaType))
            else -> builder.post((body ?: "{}").toRequestBody(jsonMediaType))
        }
        client.newCall(builder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw response.toApiException(text)
            }
            text
        }
    }

    private fun Response.toApiException(body: String): ApiException {
        var message = message
        var captchaRequired = code == 428
        var scene: String? = null
        if (body.isNotBlank()) {
            runCatching {
                val json = org.json.JSONObject(body)
                json.optString("error").takeIf { it.isNotBlank() }?.let { message = it }
                if (json.optBoolean("captcha_required")) captchaRequired = true
                json.optString("scene").takeIf { it.isNotBlank() }?.let { scene = it }
            }
        }
        return ApiException(code, null, message, captchaRequired, scene)
    }

    private inline fun <reified T> decode(text: String): T = json.decodeFromString(text)

    private inline fun <reified T> encode(value: T): String = json.encodeToString(value)
}

fun createWrenwayApi(
    baseUrl: String = ApiConfig.BASE_URL,
    tokenProvider: TokenProvider = NoopTokenProvider,
): WrenwayApi {
    val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val token = tokenProvider.accessToken()
            val request = chain.request().newBuilder().apply {
                if (!token.isNullOrBlank()) {
                    header("Authorization", "Bearer $token")
                }
                header("Accept", "application/json")
            }.build()
            chain.proceed(request)
        }
        .authenticator(object : Authenticator {
            override fun authenticate(route: Route?, response: Response): Request? {
                val original = response.request
                if (original.header("Authorization") == null || response.priorResponse != null) {
                    tokenProvider.onUnauthorized()
                    return null
                }
                val stale = original.header("Authorization")
                    ?.removePrefix("Bearer ")
                    ?.trim()
                val refreshed = tokenProvider.refreshTokenBlocking(stale)
                if (refreshed.isNullOrBlank()) {
                    if (tokenProvider.refreshRejected()) {
                        tokenProvider.onUnauthorized()
                    }
                    return null
                }
                return original.newBuilder()
                    .header("Authorization", "Bearer $refreshed")
                    .build()
            }
        })
        .build()
    return WrenwayApi(baseUrl, client)
}
