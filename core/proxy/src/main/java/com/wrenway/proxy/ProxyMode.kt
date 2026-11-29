package com.wrenway.proxy

enum class ProxyMode(val memberName: String) {
    GLOBAL("全局代理"),
    LAN("内网代理");

    companion object {
        fun fromValue(value: String?): ProxyMode =
            entries.firstOrNull { it.name == value } ?: GLOBAL
    }
}
