package com.wrenway.proxy

import android.content.Context
import android.content.Intent
import android.net.VpnService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ProxyController {
    fun prepare(context: Context): Intent? = VpnService.prepare(context)

    suspend fun connect(context: Context, yaml: String, mode: ProxyMode, deviceId: String) {
        withContext(Dispatchers.IO) {
            ProxyProfile.writeProfile(context, yaml)
            ProxySettings(context).apply {
                this.mode = mode
                this.deviceId = deviceId
            }
        }
        WrenwayVpnService.start(context)
    }

    fun stop(context: Context) = WrenwayVpnService.stop(context)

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
