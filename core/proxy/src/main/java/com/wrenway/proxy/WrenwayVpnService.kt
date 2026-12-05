package com.wrenway.proxy

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.ProxyInfo
import android.net.VpnService
import android.os.Build
import com.github.kr328.clash.common.log.Log
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.util.parseInetSocketAddress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.security.SecureRandom
import java.util.TimeZone

class WrenwayVpnService : VpnService(), CoroutineScope by CoroutineScope(SupervisorJob() + Dispatchers.Default) {

    private var startJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            shutdown()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification(R.string.proxy_notification_connecting))

        if (intent?.action == ACTION_RESTART) {
            startJob?.cancel()
            startJob = null
            releaseCore()
            startJob = launch { startTunnel() }
            return START_NOT_STICKY
        }

        if (startJob == null) {
            startJob = launch { startTunnel() }
        }

        return START_NOT_STICKY
    }

    override fun onRevoke() {
        shutdown()
    }

    override fun onDestroy() {
        startJob?.cancel()
        startJob = null
        releaseCore()
        if (ProxyRuntime.state.value !is ProxyState.Failed) {
            ProxyRuntime.update(ProxyState.Disconnected)
        }
        super.onDestroy()
    }

    private suspend fun startTunnel() {
        ProxyRuntime.update(ProxyState.Connecting)
        try {
            val profileDir = ProxyProfile.ensureProfile(this)
            val settings = ProxySettings(this)

            withContext(Dispatchers.IO) {
                Clash.reset()
                Clash.clearOverride(Clash.OverrideSlot.Session)
                ProxyOverrides.apply(settings)

                val zone = TimeZone.getDefault()
                Clash.notifyTimeZoneChanged(zone.id, zone.getOffset(System.currentTimeMillis()) / 1000)

                Clash.load(profileDir).await()

                if (!ModeSelector.apply(settings.mode)) {
                    Log.w("Apply proxy mode ${settings.mode} failed")
                }

                if (TransportSelector.hasGroup() &&
                    !TransportSelector.apply(settings.transportPreference)
                ) {
                    Log.w("Apply transport preference ${settings.transportPreference} skipped")
                }
            }

            val fd = establishTun(settings)
            attachTun(fd, settings)

            ProxyRuntime.update(ProxyState.Connected)
            ProxyRuntime.startTrafficPolling()
            updateNotification(R.string.proxy_notification_connected)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Start tunnel failed", e)
            ProxyRuntime.update(ProxyState.Failed(e.message ?: "unknown"))
            shutdown()
        }
    }

    private fun establishTun(settings: ProxySettings): Int {
        val builder = Builder()

        builder.addAddress(TUN_GATEWAY, TUN_SUBNET_PREFIX)
        if (settings.allowIpv6) {
            builder.addAddress(TUN_GATEWAY6, TUN_SUBNET_PREFIX6)
        }

        if (settings.mode == ProxyMode.LAN) {
            // Only private ranges enter the tunnel, so public traffic stays direct
            // and the core counters reflect proxied traffic exclusively.
            LAN_ROUTES.forEach { (address, prefix) -> builder.addRoute(address, prefix) }
            builder.addRoute(TUN_DNS, 32)
            if (settings.allowIpv6) {
                builder.addRoute(NET_PRIVATE6, 7)
                builder.addRoute(TUN_DNS6, 128)
            }
        } else if (settings.routeSystemTraffic) {
            builder.addRoute(NET_ANY, 0)
            if (settings.allowIpv6) {
                builder.addRoute(NET_ANY6, 0)
            }
        } else {
            builder.addRoute(TUN_DNS, 32)
            if (settings.allowIpv6) {
                builder.addRoute(TUN_DNS6, 128)
            }
        }

        builder.setBlocking(false)
        builder.setMtu(TUN_MTU)
        builder.setSession(SESSION_NAME)
        builder.addDnsServer(TUN_DNS)
        if (settings.allowIpv6) {
            builder.addDnsServer(TUN_DNS6)
        }
        builder.setConfigureIntent(launchIntent())
        builder.setMetered(false)

        if (settings.systemProxy && settings.mode != ProxyMode.LAN) {
            listenHttp()?.let { address ->
                val host = address.address?.hostAddress ?: return@let
                builder.setHttpProxy(ProxyInfo.buildDirectProxy(host, address.port))
            }
        }

        if (settings.allowBypass) {
            builder.allowBypass()
        }

        runCatching { builder.addDisallowedApplication(packageName) }

        return builder.establish()?.detachFd()
            ?: throw IllegalStateException("VpnService establish rejected by system")
    }

    private fun attachTun(fd: Int, settings: ProxySettings) {
        val gateway = buildString {
            append(TUN_GATEWAY).append('/').append(TUN_SUBNET_PREFIX)
            if (settings.allowIpv6) {
                append(',').append(TUN_GATEWAY6).append('/').append(TUN_SUBNET_PREFIX6)
            }
        }
        val portal = if (settings.allowIpv6) "$TUN_PORTAL,$TUN_PORTAL6" else TUN_PORTAL
        val dns = if (settings.dnsHijacking) NET_ANY else TUN_DNS

        Clash.startTun(
            fd = fd,
            stack = settings.tunStack,
            gateway = gateway,
            portal = portal,
            dns = dns,
            markSocket = { socket -> protect(socket) },
            querySocketUid = ::querySocketUid,
        )
    }

    private fun querySocketUid(protocol: Int, source: InetSocketAddress, target: InetSocketAddress): Int {
        return runCatching {
            getSystemService(ConnectivityManager::class.java)
                ?.getConnectionOwnerUid(protocol, source, target) ?: -1
        }.getOrElse { -1 }
    }

    private fun listenHttp(): InetSocketAddress? {
        val random = SecureRandom()
        val listenAt = "127.${1 + random.nextInt(199)}.${1 + random.nextInt(199)}.${1 + random.nextInt(199)}:0"

        return Clash.startHttp(listenAt)?.let(::parseInetSocketAddress)
    }

    private fun shutdown() {
        startJob?.cancel()
        startJob = null
        releaseCore()
        if (ProxyRuntime.state.value !is ProxyState.Failed) {
            ProxyRuntime.update(ProxyState.Disconnected)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun releaseCore() {
        ProxyRuntime.stopTrafficPolling()
        runCatching { Clash.stopTun() }
        runCatching { Clash.stopHttp() }
        runCatching { Clash.reset() }
        runCatching { Clash.clearOverride(Clash.OverrideSlot.Session) }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.proxy_notification_channel),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
        }

        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun buildNotification(textRes: Int): Notification {
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_proxy_notification)
            .setContentTitle(getString(R.string.proxy_notification_title))
            .setContentText(getString(textRes))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(launchIntent())
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun updateNotification(textRes: Int) {
        getSystemService(NotificationManager::class.java)
            ?.notify(NOTIFICATION_ID, buildNotification(textRes))
    }

    private fun launchIntent(): PendingIntent {
        val intent = requireNotNull(packageManager.getLaunchIntentForPackage(packageName)) {
            "No launch intent for $packageName"
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }

        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_START = "com.wrenway.proxy.action.START"
        const val ACTION_STOP = "com.wrenway.proxy.action.STOP"
        const val ACTION_RESTART = "com.wrenway.proxy.action.RESTART"

        private const val CHANNEL_ID = "wrenway_proxy"
        private const val NOTIFICATION_ID = 0x5750
        private const val SESSION_NAME = "Wrenway"

        private const val TUN_MTU = 9000
        private const val TUN_SUBNET_PREFIX = 30
        private const val TUN_GATEWAY = "172.19.0.1"
        private const val TUN_SUBNET_PREFIX6 = 126
        private const val TUN_GATEWAY6 = "fdfe:dcba:9876::1"
        private const val TUN_PORTAL = "172.19.0.2"
        private const val TUN_PORTAL6 = "fdfe:dcba:9876::2"
        private const val TUN_DNS = TUN_PORTAL
        private const val TUN_DNS6 = TUN_PORTAL6
        private const val NET_ANY = "0.0.0.0"
        private const val NET_ANY6 = "::"
        private const val NET_PRIVATE6 = "fc00::"

        private val LAN_ROUTES = listOf(
            "10.0.0.0" to 8,
            "172.16.0.0" to 12,
            "192.168.0.0" to 16,
            "169.254.0.0" to 16,
            "100.64.0.0" to 10,
        )

        fun start(context: Context) {
            val intent = Intent(context, WrenwayVpnService::class.java).setAction(ACTION_START)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, WrenwayVpnService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }

        fun restart(context: Context) {
            val intent = Intent(context, WrenwayVpnService::class.java).setAction(ACTION_RESTART)
            context.startForegroundService(intent)
        }
    }
}
