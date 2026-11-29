package com.wrenway.proxy

import com.github.kr328.clash.common.log.Log
import com.github.kr328.clash.core.Clash
import com.github.kr328.clash.core.model.ProxySort

internal object ModeSelector {
    fun apply(mode: ProxyMode): Boolean {
        val group = findModeGroup()
        if (group == null) {
            Log.w("Mode group with 全局代理/内网代理 not found")
            return false
        }
        return Clash.patchSelector(group, mode.memberName)
    }

    private fun findModeGroup(): String? {
        val names = runCatching { Clash.queryGroupNames(excludeNotSelectable = true) }
            .getOrNull()
            .orEmpty()

        for (name in names) {
            val members = runCatching {
                Clash.queryGroup(name, ProxySort.Default).proxies.map { it.name }
            }.getOrNull().orEmpty()

            if (members.contains(ProxyMode.GLOBAL.memberName) && members.contains(ProxyMode.LAN.memberName)) {
                return name
            }
        }
        return null
    }
}
