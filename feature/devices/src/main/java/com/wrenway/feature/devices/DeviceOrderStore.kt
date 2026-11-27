package com.wrenway.feature.devices

import android.content.Context
import com.wrenway.core.model.Device

class DeviceOrderStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("wrenway_devices", Context.MODE_PRIVATE)

    fun load(): List<String> =
        prefs.getString(KEY_ORDER, null)
            ?.split('\n')
            ?.filter { it.isNotBlank() }
            .orEmpty()

    fun save(ids: List<String>) {
        prefs.edit().putString(KEY_ORDER, ids.joinToString("\n")).apply()
    }

    fun applyOrder(devices: List<Device>): List<Device> {
        val order = load()
        if (order.isEmpty()) return devices
        val index = order.withIndex().associate { it.value to it.index }
        return devices.sortedBy { index[it.id] ?: Int.MAX_VALUE }
    }

    private companion object {
        const val KEY_ORDER = "order"
    }
}
