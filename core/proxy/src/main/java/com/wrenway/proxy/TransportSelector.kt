package com.wrenway.proxy

import com.github.kr328.clash.common.log.Log
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.model.ProxySort

internal object TransportSelector {
    fun hasGroup(): Boolean = findTransportGroup() != null

    fun apply(preference: TransportPreference): Boolean {
        val group = findTransportGroup()
        if (group == null) {
            Log.w("Transport group with 自动/Wrenway-Hysteria2/Wrenway-VLESS not found")
            return false
        }
        return runCatching { Clash.patchSelector(group, preference.memberName) }
            .getOrElse { false }
    }

    /**
     * Returns the effective transport label currently used by Mihomo. "自动" is
     * a fallback group, so resolve its selected member as well.
     */
    fun currentLabel(): String? {
        val group = findTransportGroup() ?: return null
        val selected = runCatching {
            Clash.queryGroup(group, ProxySort.Default).now
        }.getOrNull().orEmpty()
        val effective = if (selected == TransportPreference.AUTO.memberName) {
            runCatching {
                Clash.queryGroup(TransportPreference.AUTO.memberName, ProxySort.Default).now
            }.getOrNull().orEmpty()
        } else {
            selected
        }
        return when {
            effective.contains("Hysteria2", ignoreCase = true) -> "HY2"
            effective.contains("VLESS", ignoreCase = true) -> "VLESS"
            selected == TransportPreference.AUTO.memberName -> "AUTO"
            else -> null
        }
    }

    private fun findTransportGroup(): String? {
        val names = runCatching { Clash.queryGroupNames(excludeNotSelectable = true) }
            .getOrNull()
            .orEmpty()

        for (name in names) {
            val members = runCatching {
                Clash.queryGroup(name, ProxySort.Default).proxies.map { it.name }
            }.getOrNull().orEmpty()

            if (members.contains(TransportPreference.AUTO.memberName) &&
                members.contains(TransportPreference.HYSTERIA2.memberName) &&
                members.contains(TransportPreference.VLESS.memberName)
            ) {
                return name
            }
        }
        return null
    }
}
