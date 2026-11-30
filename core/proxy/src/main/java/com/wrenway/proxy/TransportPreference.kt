package com.wrenway.proxy

enum class TransportPreference(val memberName: String) {
    AUTO("自动"),
    HYSTERIA2("Wrenway-Hysteria2"),
    VLESS("Wrenway-VLESS");

    companion object {
        fun fromValue(value: String?): TransportPreference =
            entries.firstOrNull { it.name == value } ?: AUTO
    }
}
