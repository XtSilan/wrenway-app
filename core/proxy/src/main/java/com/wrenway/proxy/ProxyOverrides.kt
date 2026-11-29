package com.wrenway.proxy

import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.model.ConfigurationOverride
import com.github.kr328.clash.core.model.LogMessage

object ProxyOverrides {
    private val nameServers = listOf("223.5.5.5", "119.29.29.29", "8.8.4.4", "1.0.0.1")

    private val fakeIpFilter = listOf(
        "+.stun.*.*",
        "+.stun.*.*.*",
        "+.stun.*.*.*.*",
        "+.stun.*.*.*.*.*",
        "lens.l.google.com",
        "*.n.n.srv.nintendo.net",
        "+.stun.playstation.net",
        "xbox.*.*.microsoft.com",
        "*.*.xboxlive.com",
        "*.msftncsi.com",
        "*.msftconnecttest.com",
        "*.mcdn.bilivideo.cn",
        "WORKGROUP",
    )

    fun apply(settings: ProxySettings) {
        val dnsMode = if (settings.mode == ProxyMode.LAN) {
            ConfigurationOverride.DnsEnhancedMode.Mapping
        } else {
            settings.dnsMode.toEnhancedMode()
        }

        val override = ConfigurationOverride(
            mixedPort = settings.mixedPort,
            allowLan = settings.allowLan,
            logLevel = settings.logLevel.toLogLevel(),
            ipv6 = settings.allowIpv6,
            dns = ConfigurationOverride.Dns(
                enable = true,
                ipv6 = settings.allowIpv6,
                enhancedMode = dnsMode,
                nameServer = nameServers,
                fakeIpFilter = fakeIpFilter,
            ),
            sniffer = ConfigurationOverride.Sniffer(enable = settings.snifferEnabled),
        )

        Clash.patchOverride(Clash.OverrideSlot.Persist, override)
    }

    fun reset() {
        Clash.clearOverride(Clash.OverrideSlot.Persist)
    }
}

private fun String.toLogLevel(): LogMessage.Level = when (this) {
    "silent" -> LogMessage.Level.Silent
    "error" -> LogMessage.Level.Error
    "warning" -> LogMessage.Level.Warning
    "debug" -> LogMessage.Level.Debug
    else -> LogMessage.Level.Info
}

private fun String.toEnhancedMode(): ConfigurationOverride.DnsEnhancedMode = when (this) {
    "normal" -> ConfigurationOverride.DnsEnhancedMode.None
    "redir-host" -> ConfigurationOverride.DnsEnhancedMode.Mapping
    else -> ConfigurationOverride.DnsEnhancedMode.FakeIp
}
