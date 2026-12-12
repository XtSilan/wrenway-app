package com.wrenway.core.model

enum class DeviceStatus {
    ONLINE,
    OFFLINE,
    ERROR,
    CONNECTING,
}

data class Device(
    val id: String,
    val name: String,
    val room: String,
    val agentName: String,
    val status: DeviceStatus,
    val errorMessage: String? = null,
    val kind: String = "",
    val agentId: String = "",
    val hostname: String = "",
    val agentVersion: String = "",
    val latestAgentVersion: String = "",
    val subscriptionUrl: String = "",
    val platform: String = "",
    val distro: String = "",
    val distroLike: String = "",
    val distroVersion: String = "",
    val shared: Boolean = false,
    val sharing: Boolean = false,
    val shareId: String = "",
    val shareStatus: String = "",
    val ownerName: String = "",
    val ownerEmail: String = "",
    /** Relay assignment version the subscription URL currently renders. */
    val subscriptionVersion: String = "",
)

data class DeviceShare(
    val id: String,
    val deviceId: String,
    val deviceName: String = "",
    val recipientName: String = "",
    val recipientEmail: String = "",
    val status: String = "pending",
    val expiresAt: String = "",
    val claimedAt: String? = null,
    val createdAt: String = "",
    val usedBytes: Long = 0,
    val url: String = "",
) {
    val isPending: Boolean get() = status == "pending"
    val isActive: Boolean get() = status == "active"
    val isDisabled: Boolean get() = status == "disabled"
}

data class TransportLease(
    val effectiveTransport: String = "",
    val agentTransport: String = "",
    val legacy: Boolean = false,
    val leaseId: String? = null,
    val expiresAt: String? = null,
    val subscriptionVersion: String = "",
)

data class TrafficUsage(
    val limitBytes: Long?,
    val uploadBytes: Long,
    val downloadBytes: Long,
) {
    val usedBytes: Long
        get() = uploadBytes + downloadBytes

    val remainingBytes: Long?
        get() = limitBytes?.let { (it - usedBytes).coerceAtLeast(0L) }
}

data class TrafficPoint(
    val timestamp: String,
    val uploadBytes: Long,
    val downloadBytes: Long,
)

data class TrafficHistory(
    val range: String,
    val bucketSeconds: Long,
    val points: List<TrafficPoint>,
) {
    val totalUploadBytes: Long get() = points.sumOf { it.uploadBytes }
    val totalDownloadBytes: Long get() = points.sumOf { it.downloadBytes }
}

data class AppRelease(
    val versionName: String,
    val versionCode: Int,
    val notes: String,
    val apkUrl: String,
    val sha256: String,
    val sizeBytes: Long,
    val minVersionCode: Int,
    val publishedAt: String? = null,
    /** ABI suffix of the selected asset, e.g. arm64-v8a; empty for universal. */
    val abi: String = "",
)

enum class AppUpdateErrorKind {
    NETWORK,
    SERVER,
    HTTP,
    CHECKSUM,
    STORAGE,
    PROTOCOL,
}

data class AppUpdateState(
    val visible: Boolean = false,
    val checking: Boolean = false,
    val release: AppRelease? = null,
    val upToDate: Boolean = false,
    val downloading: Boolean = false,
    val paused: Boolean = false,
    val resumable: Boolean = false,
    val downloaded: Boolean = false,
    val downloadedBytes: Long = 0,
    val totalBytes: Long = 0,
    val error: String? = null,
    val errorKind: AppUpdateErrorKind? = null,
)

enum class SubscriptionStatus {
    ACTIVE,
    EXHAUSTED,
    SUSPENDED,
    PAUSED,
    EXPIRED,
}

data class Subscription(
    val id: String,
    val name: String,
    val deviceId: String,
    val boundDevice: String,
    val deviceName: String,
    val tags: List<String>,
    val traffic: TrafficUsage,
    val hasTraffic: Boolean = true,
    val uploadLimitBps: Long?,
    val downloadLimitBps: Long?,
    val subscriptionUrl: String,
    val status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
    val subscriptionVersion: String = "",
)

data class User(
    val id: String,
    val name: String,
    val email: String? = null,
    val avatarUrl: String? = null,
)

data class IpInfo(
    val ip: String,
    val countryCode: String,
    val country: String,
    val isp: String,
    val location: String,
)
