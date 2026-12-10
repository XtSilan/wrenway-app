package com.wrenway.proxy

import android.content.Context

class ProxySettings(context: Context) {
    private val prefs = context.getSharedPreferences("wrenway_proxy", Context.MODE_PRIVATE)

    var mode: ProxyMode
        get() = ProxyMode.fromValue(prefs.getString("mode", null))
        set(value) = prefs.edit().putString("mode", value.name).apply()

    var deviceId: String
        get() = prefs.getString("device_id", null).orEmpty()
        set(value) = prefs.edit().putString("device_id", value).apply()

    /**
     * Stable per-install identifier used to scope a temporary transport lease
     * to this App. Two Apps sharing one device get different ids, so one App
     * switching to VLESS does not tear down the other App's Hysteria2 session.
     */
    val clientId: String
        get() {
            prefs.getString("client_id", null)?.takeIf { it.isNotBlank() }?.let { return it }
            val generated = java.util.UUID.randomUUID().toString()
            prefs.edit().putString("client_id", generated).apply()
            return generated
        }

    var transportPreference: TransportPreference
        get() = TransportPreference.fromValue(prefs.getString("transport_preference", null))
        set(value) = prefs.edit().putString("transport_preference", value.name).apply()

    var routeSystemTraffic: Boolean
        get() = prefs.getBoolean("route_system_traffic", true)
        set(value) = prefs.edit().putBoolean("route_system_traffic", value).apply()

    var dnsHijacking: Boolean
        get() = prefs.getBoolean("dns_hijacking", true)
        set(value) = prefs.edit().putBoolean("dns_hijacking", value).apply()

    var allowBypass: Boolean
        get() = prefs.getBoolean("allow_bypass", true)
        set(value) = prefs.edit().putBoolean("allow_bypass", value).apply()

    var systemProxy: Boolean
        get() = prefs.getBoolean("system_proxy", true)
        set(value) = prefs.edit().putBoolean("system_proxy", value).apply()

    var allowIpv6: Boolean
        get() = prefs.getBoolean("allow_ipv6", false)
        set(value) = prefs.edit().putBoolean("allow_ipv6", value).apply()

    var tunStack: String
        get() = prefs.getString("tun_stack", "gvisor") ?: "gvisor"
        set(value) = prefs.edit().putString("tun_stack", value).apply()

    var allowLan: Boolean
        get() = prefs.getBoolean("allow_lan", false)
        set(value) = prefs.edit().putBoolean("allow_lan", value).apply()

    var logLevel: String
        get() = prefs.getString("log_level", "info") ?: "info"
        set(value) = prefs.edit().putString("log_level", value).apply()

    var mixedPort: Int
        get() = prefs.getInt("mixed_port", 7890)
        set(value) = prefs.edit().putInt("mixed_port", value.coerceIn(0, 65535)).apply()

    var snifferEnabled: Boolean
        get() = prefs.getBoolean("sniffer_enabled", false)
        set(value) = prefs.edit().putBoolean("sniffer_enabled", value).apply()

    var dnsMode: String
        get() = prefs.getString("dns_mode", "fake-ip") ?: "fake-ip"
        set(value) = prefs.edit().putString("dns_mode", value).apply()

    fun resetOverrides() {
        prefs.edit()
            .remove("allow_lan")
            .remove("log_level")
            .remove("mixed_port")
            .remove("sniffer_enabled")
            .remove("dns_mode")
            .remove("allow_ipv6")
            .remove("tun_stack")
            .apply()
    }
}
