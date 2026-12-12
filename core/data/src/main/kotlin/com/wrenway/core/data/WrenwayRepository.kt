package com.wrenway.core.data

import com.wrenway.core.auth.AuthManager
import com.wrenway.core.model.AppRelease
import com.wrenway.core.model.Device
import com.wrenway.core.model.DeviceShare
import com.wrenway.core.model.DeviceStatus
import com.wrenway.core.model.Subscription
import com.wrenway.core.model.SubscriptionStatus
import com.wrenway.core.model.TrafficHistory
import com.wrenway.core.model.TrafficPoint
import com.wrenway.core.model.TrafficUsage
import com.wrenway.core.model.TransportLease
import com.wrenway.core.model.User
import com.wrenway.core.network.ApiException
import com.wrenway.core.network.AppReleaseDto
import com.wrenway.core.network.CreateSubscriptionRequest
import com.wrenway.core.network.DeviceDto
import com.wrenway.core.network.DeviceShareDto
import com.wrenway.core.network.PairingClaimRequest
import com.wrenway.core.network.PairingSessionDto
import com.wrenway.core.network.QrApproveRequest
import com.wrenway.core.network.SubscriptionDto
import com.wrenway.core.network.SubscriptionProfile
import com.wrenway.core.network.TrafficHistoryDto
import com.wrenway.core.network.TransportLeaseResponse
import com.wrenway.core.network.UpdateDeviceRequest
import com.wrenway.core.network.UpdateSubscriptionRequest
import com.wrenway.core.network.WrenwayApi
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.net.URLEncoder

data class WrenwaySnapshot(
    val user: User?,
    val devices: List<Device>,
    val subscriptions: List<Subscription>,
)

class WrenwayRepository(
    private val api: WrenwayApi,
    private val publicApi: WrenwayApi,
    private val authManager: AuthManager,
) {
    private val mutex = Mutex()
    private var cachedDevices: List<Device> = emptyList()
    private var cachedSubscriptions: List<Subscription> = emptyList()
    private var cachedUser: User? = null

    val devicesCache: List<Device> get() = cachedDevices
    val subscriptionsCache: List<Subscription> get() = cachedSubscriptions
    val userCache: User? get() = cachedUser

    suspend fun loadAll(): WrenwaySnapshot = mutex.withLock {
        val user = api.me().user.toUser()
        val devices = api.devices().devices.map { it.toDevice() }
        val subscriptions = api.allSubscriptions().subscriptions.map { it.toSubscription() }
        cachedUser = user
        cachedDevices = devices
        cachedSubscriptions = subscriptions
        WrenwaySnapshot(user, devices, subscriptions)
    }

    suspend fun updateDevice(id: String, agentName: String, agentId: String): Device {
        val updated = api.updateDevice(
            id,
            UpdateDeviceRequest(name = "", agentId = agentId, agentName = agentName),
        ).device.toDevice()
        cachedDevices = cachedDevices.map { if (it.id == id) updated else it }
        return updated
    }

    suspend fun deleteDevice(id: String) {
        api.deleteDevice(id)
        cachedDevices = cachedDevices.filterNot { it.id == id }
        cachedSubscriptions = cachedSubscriptions.filterNot { it.deviceId == id }
    }

    suspend fun deviceShares(deviceId: String): List<DeviceShare> =
        api.deviceShares(deviceId).shares.map { it.toDeviceShare() }

    suspend fun createDeviceShare(deviceId: String): DeviceShare =
        api.createDeviceShare(deviceId).share.toDeviceShare()

    suspend fun updateDeviceShare(id: String, status: String): DeviceShare =
        api.updateDeviceShare(id, status).share.toDeviceShare()

    suspend fun deleteDeviceShare(id: String) {
        api.deleteDeviceShare(id)
    }

    suspend fun requestAgentUpdate(deviceId: String) {
        api.requestAgentUpdate(deviceId)
    }

    suspend fun createSubscription(
        deviceId: String,
        name: String,
        trafficLimitBytes: Long?,
        uploadLimitMbps: Long,
        downloadLimitMbps: Long,
    ): Subscription {
        val subscription = api.createSubscription(
            deviceId,
            CreateSubscriptionRequest(
                name = name,
                trafficLimitBytes = trafficLimitBytes,
                uploadLimitBps = uploadLimitMbps * MEGABIT,
                downloadLimitBps = downloadLimitMbps * MEGABIT,
            ),
        ).subscription.toSubscription()
        cachedSubscriptions = listOf(subscription) + cachedSubscriptions.filterNot { it.id == subscription.id }
        return subscription
    }

    suspend fun updateSubscription(
        id: String,
        name: String,
        trafficLimitBytes: Long?,
        uploadLimitMbps: Long,
        downloadLimitMbps: Long,
    ): Subscription {
        val subscription = api.updateSubscription(
            id,
            UpdateSubscriptionRequest(
                name = name,
                trafficLimitBytes = trafficLimitBytes,
                uploadLimitBps = uploadLimitMbps * MEGABIT,
                downloadLimitBps = downloadLimitMbps * MEGABIT,
            ),
        ).subscription.toSubscription()
        cachedSubscriptions = cachedSubscriptions.map { if (it.id == id) subscription else it }
        return subscription
    }

    suspend fun deleteSubscription(id: String) {
        api.deleteSubscription(id)
        cachedSubscriptions = cachedSubscriptions.filterNot { it.id == id }
    }

    suspend fun resetSubscriptionUsage(id: String): Subscription {
        val subscription = api.resetSubscriptionUsage(id).subscription.toSubscription()
        cachedSubscriptions = cachedSubscriptions.map { if (it.id == id) subscription else it }
        return subscription
    }

    suspend fun trafficHistory(deviceId: String, range: String): TrafficHistory =
        api.trafficHistory(deviceId, range).toTrafficHistory()

    suspend fun latestAppRelease(): AppRelease = publicApi.appLatest().toAppRelease()

    suspend fun fetchDeviceProfile(device: Device, clientId: String = ""): SubscriptionProfile {
        require(device.subscriptionUrl.isNotBlank()) { "设备没有可用的订阅地址" }
        val url = if (clientId.isBlank()) {
            device.subscriptionUrl
        } else {
            val separator = if (device.subscriptionUrl.contains('?')) '&' else '?'
            device.subscriptionUrl + separator + "client_id=" + URLEncoder.encode(clientId, "UTF-8")
        }
        return api.downloadProfile(url)
    }

    /**
     * Re-reads the device list without touching subscriptions or the user. Used
     * by the foreground / connection checks to compare subscription versions.
     */
    suspend fun refreshDevices(): List<Device> = mutex.withLock {
        val devices = api.devices().devices.map { it.toDevice() }
        cachedDevices = devices
        devices
    }

    suspend fun prepareTransport(
        deviceId: String,
        transport: String,
        clientId: String = "",
    ): TransportLease =
        try {
            api.createTransportLease(deviceId, transport, clientId).toTransportLease()
        } catch (error: ApiException) {
            // An older control plane has no lease endpoint; keep the legacy
            // dual-transport profile path working.
            if (error.statusCode == 404) TransportLease(legacy = true) else throw error
        }

    suspend fun releaseTransportLease(deviceId: String, clientId: String = "") {
        try {
            api.releaseTransportLease(deviceId, clientId)
        } catch (error: ApiException) {
            if (error.statusCode != 404) throw error
        }
    }

    suspend fun pairingSession(sessionId: String): PairingSessionDto =
        publicApi.pairingSession(sessionId).session

    suspend fun touchPairing(sessionId: String): PairingSessionDto =
        publicApi.touchPairing(sessionId).session

    suspend fun claimPairing(
        sessionId: String,
        code: String?,
        secret: String?,
        deviceName: String?,
    ): Device {
        val device = api.claimPairing(
            sessionId,
            PairingClaimRequest(code = code, secret = secret, deviceName = deviceName),
        ).device.toDevice()
        cachedDevices = listOf(device) + cachedDevices.filterNot { it.id == device.id }
        return device
    }

    suspend fun approveQrLogin(sessionId: String, secret: String) {
        api.approveQrLogin(sessionId, QrApproveRequest(secret))
    }

    private companion object {
        const val MEGABIT = 1_000_000L
    }
}

private fun com.wrenway.core.network.UserDto.toUser(): User = User(
    id = id,
    name = displayName?.takeIf { it.isNotBlank() } ?: email?.takeIf { it.isNotBlank() } ?: "Wrenway 用户",
    email = email,
    avatarUrl = avatarUrl,
)

private fun TrafficHistoryDto.toTrafficHistory(): TrafficHistory = TrafficHistory(
    range = range,
    bucketSeconds = bucketSeconds,
    points = points.map { TrafficPoint(it.ts, it.uploadBytes, it.downloadBytes) },
)

private fun AppReleaseDto.toAppRelease(): AppRelease = AppRelease(
    versionName = versionName,
    versionCode = versionCode,
    notes = notes,
    apkUrl = apkUrl,
    sha256 = sha256,
    sizeBytes = sizeBytes,
    minVersionCode = minVersionCode,
    publishedAt = publishedAt,
)

private fun TransportLeaseResponse.toTransportLease(): TransportLease = TransportLease(
    effectiveTransport = effectiveTransport,
    agentTransport = agentTransport,
    legacy = legacy,
    leaseId = leaseId,
    expiresAt = expiresAt,
    subscriptionVersion = subscriptionVersion,
)

private fun DeviceDto.toDevice(): Device {
    val status = when {
        !agentAvailable -> DeviceStatus.OFFLINE
        !subscriptionError.isNullOrBlank() -> DeviceStatus.ERROR
        !subscriptionAvailable -> DeviceStatus.CONNECTING
        else -> DeviceStatus.ONLINE
    }
    return Device(
        id = id,
        name = name,
        room = agentName?.takeIf { it.isNotBlank() } ?: kind.ifBlank { "设备" },
        agentName = agentName.orEmpty(),
        status = status,
        errorMessage = subscriptionError,
        kind = kind,
        agentId = agentId.orEmpty(),
        hostname = hostname.orEmpty(),
        agentVersion = agentVersion.orEmpty(),
        latestAgentVersion = latestAgentVersion.orEmpty(),
        subscriptionUrl = subscriptionUrl.orEmpty(),
        platform = platform.orEmpty(),
        distro = distro.orEmpty(),
        distroLike = distroLike.orEmpty(),
        distroVersion = distroVersion.orEmpty(),
        shared = shared,
        sharing = sharing,
        shareId = shareId.orEmpty(),
        shareStatus = shareStatus.orEmpty(),
        ownerName = ownerName.orEmpty(),
        ownerEmail = ownerEmail.orEmpty(),
        subscriptionVersion = subscriptionVersion.orEmpty(),
    )
}

private fun DeviceShareDto.toDeviceShare(): DeviceShare = DeviceShare(
    id = id,
    deviceId = deviceId,
    deviceName = deviceName.orEmpty(),
    recipientName = recipientName.orEmpty(),
    recipientEmail = recipientEmail.orEmpty(),
    status = status,
    expiresAt = expiresAt,
    claimedAt = claimedAt,
    createdAt = createdAt,
    usedBytes = usedBytes,
    url = url.orEmpty(),
)

private fun SubscriptionDto.toSubscription(): Subscription {
    val usage = TrafficUsage(
        limitBytes = traffic?.limitBytes,
        uploadBytes = traffic?.usedUploadBytes ?: 0,
        downloadBytes = traffic?.usedDownloadBytes ?: 0,
    )
    return Subscription(
        id = id,
        name = name,
        deviceId = deviceId,
        boundDevice = boundDevice.orEmpty(),
        deviceName = deviceName.orEmpty(),
        tags = tags,
        traffic = usage,
        hasTraffic = traffic != null,
        uploadLimitBps = uploadLimitBps,
        downloadLimitBps = downloadLimitBps,
        subscriptionUrl = subscriptionUrl.orEmpty(),
        status = when (status?.lowercase()) {
            "exhausted" -> SubscriptionStatus.EXHAUSTED
            "suspended" -> SubscriptionStatus.SUSPENDED
            "paused" -> SubscriptionStatus.PAUSED
            "expired" -> SubscriptionStatus.EXPIRED
            else -> SubscriptionStatus.ACTIVE
        },
        subscriptionVersion = subscriptionVersion.orEmpty(),
    )
}
