package com.wrenway.proxy

import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.github.kr328.clash.common.log.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ProxyController {
    fun prepare(context: Context): Intent? = VpnService.prepare(context)

    suspend fun connect(
        context: Context,
        yaml: String,
        mode: ProxyMode,
        deviceId: String,
        subscriptionVersion: String = "",
    ) {
        withContext(Dispatchers.IO) {
            ProxyProfile.writeProfile(context, yaml)
            ProxySettings(context).apply {
                this.mode = mode
                this.deviceId = deviceId
                setSubscriptionVersion(deviceId, subscriptionVersion)
            }
        }
        // A relay change reconnects through the same entry point. When the
        // tunnel is already running the profile is only picked up by a restart.
        val active = ProxyRuntime.state.value.let {
            it == ProxyState.Connected || it == ProxyState.Connecting
        }
        if (active) WrenwayVpnService.restart(context) else WrenwayVpnService.start(context)
    }

    fun stop(context: Context) = WrenwayVpnService.stop(context)

    /** Effective transport selected by Mihomo, for the home status line. */
    fun currentTransportLabel(): String? = TransportSelector.currentLabel()

    /**
     * Applies the transport preference to the live tunnel without restarting the VPN.
     * Older profiles without the transport group are skipped harmlessly.
     */
    suspend fun applyTransport(context: Context, preference: TransportPreference): Boolean =
        withContext(Dispatchers.IO) {
            if (ProxyRuntime.state.value != ProxyState.Connected) return@withContext true
            if (!TransportSelector.apply(preference)) {
                Log.w("Apply transport preference $preference skipped")
                false
            } else {
                true
            }
        }

    suspend fun applyMode(context: Context, mode: ProxyMode): Boolean = withContext(Dispatchers.IO) {
        val settings = ProxySettings(context)
        val active = ProxyRuntime.state.value.let {
            it == ProxyState.Connected || it == ProxyState.Connecting
        }
        settings.mode = mode

        if (active) {
            // TUN routes are fixed at establish(); rebuild the tunnel so LAN mode can
            // restrict routing to private ranges. Session duration and counters survive.
            ProxyRuntime.beginModeSwitch()
            WrenwayVpnService.restart(context)
        }
        true
    }
}
