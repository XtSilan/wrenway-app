package com.wrenway.core.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

object ApiConfig {
    const val BASE_URL = "https://wren.rqyun.com.cn/"
}

@Serializable
data class AuthRuntimeDto(
    val issuer: String = "",
    @SerialName("client_id") val clientId: String = "",
    val resource: String? = null,
    val mode: String = "local",
    @SerialName("registration_enabled") val registrationEnabled: Boolean = false,
    @SerialName("registration_fields") val registrationFields: RegistrationFieldsDto = RegistrationFieldsDto(),
    @SerialName("require_email_verify") val requireEmailVerify: Boolean = false,
    @SerialName("login_methods") val loginMethods: LoginMethodsDto = LoginMethodsDto(),
    @SerialName("password_reset") val passwordReset: Boolean = false,
    @SerialName("smtp_ready") val smtpReady: Boolean = false,
    @SerialName("email_code") val emailCode: EmailCodePolicyDto = EmailCodePolicyDto(),
)

@Serializable
data class EmailCodePolicyDto(
    @SerialName("cooldown_seconds") val cooldownSeconds: Int = 60,
    @SerialName("ttl_seconds") val ttlSeconds: Int = 300,
)

@Serializable
data class RegistrationFieldsDto(
    val email: Boolean = true,
    val username: Boolean = false,
    val phone: Boolean = false,
    @SerialName("display_name") val displayName: Boolean = false,
)

@Serializable
data class LoginMethodsDto(
    val password: Boolean = true,
    val phone: Boolean = false,
    val qr: Boolean = false,
)

@Serializable
data class EmailCodeRequest(
    val email: String,
    val purpose: String,
    val captcha: CaptchaPayload? = null,
)

@Serializable
data class EmailCodeSendResponse(
    val sent: Boolean = false,
    val minutes: String? = null,
    @SerialName("cooldown_seconds") val cooldownSeconds: Int = 60,
    @SerialName("remaining_seconds") val remainingSeconds: Int = 0,
)

@Serializable
data class EmailCodeStatusResponse(
    @SerialName("can_send") val canSend: Boolean = true,
    @SerialName("remaining_seconds") val remainingSeconds: Int = 0,
    @SerialName("cooldown_seconds") val cooldownSeconds: Int = 60,
    @SerialName("hourly_limit") val hourlyLimit: Int = 0,
    @SerialName("hourly_used") val hourlyUsed: Int = 0,
    @SerialName("minute_limit") val minuteLimit: Int = 0,
    @SerialName("minute_used") val minuteUsed: Int = 0,
    val reason: String = "",
    val message: String = "",
)

@Serializable
data class EmailRequest(
    val email: String,
    val captcha: CaptchaPayload? = null,
)

@Serializable
data class VerifyResetCodeRequest(
    val email: String,
    val code: String,
    val captcha: CaptchaPayload? = null,
)

@Serializable
data class VerifyResetCodeResponse(
    @SerialName("reset_token") val resetToken: String,
    val email: String = "",
)

@Serializable
data class PasswordResetRequest(
    val email: String,
    @SerialName("reset_token") val resetToken: String,
    @SerialName("new_password") val newPassword: String,
    val captcha: CaptchaPayload? = null,
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String,
    val captcha: CaptchaPayload? = null,
)

@Serializable
data class RegisterRequest(
    val email: String,
    val password: String,
    @SerialName("display_name") val displayName: String? = null,
    val username: String? = null,
    val phone: String? = null,
    @SerialName("email_code") val emailCode: String? = null,
    val captcha: CaptchaPayload? = null,
)

@Serializable
data class CaptchaPayload(
    @SerialName("lot_number") val lotNumber: String,
    @SerialName("captcha_output") val captchaOutput: String,
    @SerialName("pass_token") val passToken: String,
    @SerialName("gen_time") val genTime: String,
)

@Serializable
data class CaptchaConfigDto(
    val enabled: Boolean = false,
    @SerialName("captcha_id") val captchaId: String = "",
    val mode: String = "off",
    val scenes: Map<String, Boolean> = emptyMap(),
    @SerialName("ticket_ttl_seconds") val ticketTtlSeconds: Int = 120,
)

@Serializable
data class LogoutRequest(
    @SerialName("refresh_token") val refreshToken: String,
)

@Serializable
data class AuthSessionResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
    @SerialName("user") val user: UserDto? = null,
)

@Serializable
data class AuthRefreshRequest(
    @SerialName("refresh_token") val refreshToken: String,
)

@Serializable
data class AuthTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null,
    @SerialName("error") val error: String? = null,
    @SerialName("error_description") val errorDescription: String? = null,
)

@Serializable
data class MeResponse(val user: UserDto)

@Serializable
data class UserDto(
    val id: String,
    @SerialName("display_name") val displayName: String? = null,
    val email: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
)

@Serializable
data class DevicesResponse(val devices: List<DeviceDto> = emptyList())

@Serializable
data class DeviceResponse(val device: DeviceDto)

@Serializable
data class TransportLeaseRequest(
    val transport: String,
    @SerialName("client_id") val clientId: String = "",
)

@Serializable
data class TransportLeaseResponse(
    @SerialName("effective_transport") val effectiveTransport: String = "",
    @SerialName("agent_transport") val agentTransport: String = "",
    val legacy: Boolean = false,
    @SerialName("lease_id") val leaseId: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("subscription_version") val subscriptionVersion: String = "",
)

/**
 * A downloaded mihomo profile plus the relay assignment version the server
 * rendered it from. The version is compared later to detect a relay change.
 */
data class SubscriptionProfile(
    val yaml: String,
    val subscriptionVersion: String = "",
)

@Serializable
data class UpdateDeviceRequest(
    val name: String,
    val kind: String = "",
    @SerialName("agent_id") val agentId: String = "",
    @SerialName("agent_name") val agentName: String = "",
)

@Serializable
data class DeviceDto(
    val id: String,
    val name: String,
    val kind: String,
    @SerialName("hostname") val hostname: String? = null,
    @SerialName("agent_id") val agentId: String? = null,
    @SerialName("agent_name") val agentName: String? = null,
    val platform: String? = null,
    val distro: String? = null,
    @SerialName("distro_like") val distroLike: String? = null,
    @SerialName("distro_version") val distroVersion: String? = null,
    @SerialName("agent_version") val agentVersion: String? = null,
    @SerialName("latest_agent_version") val latestAgentVersion: String? = null,
    @SerialName("agent_available") val agentAvailable: Boolean = false,
    @SerialName("subscription_available") val subscriptionAvailable: Boolean = false,
    @SerialName("subscription_error") val subscriptionError: String? = null,
    @SerialName("subscription_url") val subscriptionUrl: String? = null,
    @SerialName("subscription_version") val subscriptionVersion: String? = null,
    val shared: Boolean = false,
    val sharing: Boolean = false,
    @SerialName("share_id") val shareId: String? = null,
    @SerialName("share_status") val shareStatus: String? = null,
    @SerialName("owner_name") val ownerName: String? = null,
    @SerialName("owner_email") val ownerEmail: String? = null,
)

@Serializable
data class DeviceSharesResponse(val shares: List<DeviceShareDto> = emptyList())

@Serializable
data class DeviceShareResponse(val share: DeviceShareDto)

@Serializable
data class UpdateShareStatusRequest(val status: String)

@Serializable
data class DeviceShareDto(
    val id: String,
    @SerialName("device_id") val deviceId: String = "",
    @SerialName("device_name") val deviceName: String? = null,
    @SerialName("recipient_name") val recipientName: String? = null,
    @SerialName("recipient_email") val recipientEmail: String? = null,
    val status: String = "pending",
    @SerialName("expires_at") val expiresAt: String = "",
    @SerialName("claimed_at") val claimedAt: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("used_bytes") val usedBytes: Long = 0,
    val url: String? = null,
)

@Serializable
data class TrafficDto(
    @SerialName("limit_bytes") val limitBytes: Long? = null,
    @SerialName("used_upload_bytes") val usedUploadBytes: Long = 0,
    @SerialName("used_download_bytes") val usedDownloadBytes: Long = 0,
    @SerialName("used_bytes") val usedBytes: Long = 0,
    @SerialName("remaining_bytes") val remainingBytes: Long? = null,
    @SerialName("unlimited") val unlimited: Boolean = false,
)

@Serializable
data class SubscriptionDto(
    val id: String,
    val name: String,
    @SerialName("device_id") val deviceId: String,
    @SerialName("bound_device") val boundDevice: String? = null,
    @SerialName("device_name") val deviceName: String? = null,
    val tags: List<String> = emptyList(),
    val traffic: TrafficDto? = null,
    @SerialName("upload_limit_bps") val uploadLimitBps: Long? = null,
    @SerialName("download_limit_bps") val downloadLimitBps: Long? = null,
    @SerialName("subscription_url") val subscriptionUrl: String? = null,
    @SerialName("subscription_version") val subscriptionVersion: String? = null,
    val status: String? = null,
)

@Serializable
data class SubscriptionsResponse(val subscriptions: List<SubscriptionDto> = emptyList())

@Serializable
data class TrafficHistoryDto(
    val range: String = "",
    @SerialName("bucket_seconds") val bucketSeconds: Long = 0,
    val points: List<TrafficPointDto> = emptyList(),
)

@Serializable
data class TrafficPointDto(
    val ts: String = "",
    @SerialName("upload_bytes") val uploadBytes: Long = 0,
    @SerialName("download_bytes") val downloadBytes: Long = 0,
)

@Serializable
data class PairingSessionResponse(val session: PairingSessionDto)

@Serializable
data class QrApproveRequest(val secret: String)

@Serializable
data class PairingSessionDto(
    val id: String,
    val mode: String = "code",
    val name: String = "",
    val platform: String = "",
    val status: String = "pending",
    val touched: Boolean = false,
    @SerialName("agent_id") val agentId: String? = null,
    @SerialName("device_id") val deviceId: String? = null,
)

@Serializable
data class PairingClaimRequest(
    val code: String? = null,
    val secret: String? = null,
    @SerialName("device_name") val deviceName: String? = null,
)

@Serializable
data class PairingClaimResponse(
    val agent: PairingAgentDto,
    val device: DeviceDto,
    val message: String? = null,
)

@Serializable
data class PairingAgentDto(
    val id: String,
    val name: String,
    val platform: String? = null,
)

@Serializable
data class CreateSubscriptionResponse(val subscription: SubscriptionDto)

@Serializable
data class CreateSubscriptionRequest(
    val name: String,
    @SerialName("traffic_limit_bytes") val trafficLimitBytes: Long? = null,
    @SerialName("upload_limit_bps") val uploadLimitBps: Long = 0,
    @SerialName("download_limit_bps") val downloadLimitBps: Long = 0,
)

@Serializable
data class UpdateSubscriptionRequest(
    val name: String,
    @SerialName("traffic_limit_bytes") val trafficLimitBytes: Long?,
    @SerialName("upload_limit_bps") val uploadLimitBps: Long,
    @SerialName("download_limit_bps") val downloadLimitBps: Long,
)

@Serializable
data class AppReleaseDto(
    @SerialName("version_name") val versionName: String = "",
    @SerialName("version_code") val versionCode: Int = 0,
    val notes: String = "",
    @SerialName("apk_url") val apkUrl: String = "",
    val sha256: String = "",
    @SerialName("size_bytes") val sizeBytes: Long = 0,
    @SerialName("min_version_code") val minVersionCode: Int = 0,
    @SerialName("published_at") val publishedAt: String? = null,
)
