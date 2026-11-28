package com.wrenway.feature.devices

import com.wrenway.core.model.Device
import com.wrenway.core.model.DeviceStatus
import com.wrenway.core.model.Subscription
import com.wrenway.core.model.SubscriptionStatus
import com.wrenway.core.model.TrafficUsage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceDetailRulesTest {

    private fun subscription(
        status: SubscriptionStatus = SubscriptionStatus.ACTIVE,
        hasTraffic: Boolean = true,
        usedBytes: Long = 0,
        limitBytes: Long? = 100L,
    ): Subscription = Subscription(
        id = "sub-1",
        name = "Home",
        deviceId = "device-1",
        boundDevice = "agent-1",
        deviceName = "device",
        tags = emptyList(),
        traffic = TrafficUsage(
            limitBytes = limitBytes,
            uploadBytes = usedBytes / 2,
            downloadBytes = usedBytes - usedBytes / 2,
        ),
        hasTraffic = hasTraffic,
        uploadLimitBps = null,
        downloadLimitBps = null,
        subscriptionUrl = "",
        status = status,
    )

    @Test
    fun `no traffic data reports no progress and neutral tone`() {
        val value = subscription(hasTraffic = false, limitBytes = null)
        assertNull(subscriptionProgress(value))
        assertEquals(UsageTone.NONE, subscriptionTone(value))
    }

    @Test
    fun `unlimited plan never invents a percentage`() {
        val value = subscription(limitBytes = null, usedBytes = 5_000L)
        assertNull(subscriptionProgress(value))
        assertEquals(UsageTone.NONE, subscriptionTone(value))
    }

    @Test
    fun `zero limit is treated as unlimited`() {
        val value = subscription(limitBytes = 0L, usedBytes = 5_000L)
        assertNull(subscriptionProgress(value))
        assertEquals(UsageTone.NONE, subscriptionTone(value))
    }

    @Test
    fun `limited plan reports real ratio and clamps overuse`() {
        assertEquals(
            0.5f,
            subscriptionProgress(subscription(usedBytes = 50, limitBytes = 100))!!,
            0.0001f,
        )
        assertEquals(
            1f,
            subscriptionProgress(subscription(usedBytes = 150, limitBytes = 100))!!,
            0.0001f,
        )
    }

    @Test
    fun `warning starts at 80 percent and alert at 95 percent`() {
        assertEquals(UsageTone.NORMAL, subscriptionTone(subscription(usedBytes = 79)))
        assertEquals(UsageTone.WARNING, subscriptionTone(subscription(usedBytes = 80)))
        assertEquals(UsageTone.WARNING, subscriptionTone(subscription(usedBytes = 94)))
        assertEquals(UsageTone.ALERT, subscriptionTone(subscription(usedBytes = 95)))
    }

    @Test
    fun `inactive subscription is disabled regardless of quota`() {
        assertEquals(
            UsageTone.DISABLED,
            subscriptionTone(subscription(status = SubscriptionStatus.EXPIRED, usedBytes = 10)),
        )
        assertEquals(
            UsageTone.DISABLED,
            subscriptionTone(subscription(status = SubscriptionStatus.EXHAUSTED, limitBytes = null)),
        )
    }

    @Test
    fun `detail title prefers live agent name then route hint`() {
        val device = Device(
            id = "device-1",
            name = "name",
            room = "",
            agentName = "Agent",
            status = DeviceStatus.ONLINE,
        )
        assertEquals("Agent", detailTitle(device, "hint"))
        assertEquals("hint", detailTitle(null, "hint"))
        assertEquals("hint", detailTitle(device.copy(agentName = " "), "hint"))
    }
}
