package com.wrenway.core.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubscriptionPatchEncodingTest {

    @Test
    fun `unlimited patch sends an explicit null limit`() {
        val body = encodeSubscriptionPatch(
            UpdateSubscriptionRequest(
                name = "plan",
                trafficLimitBytes = null,
                uploadLimitBps = 0,
                downloadLimitBps = 0,
            ),
        )
        assertTrue(body, body.contains("\"traffic_limit_bytes\":null"))
    }

    @Test
    fun `limited patch keeps the quota`() {
        val body = encodeSubscriptionPatch(
            UpdateSubscriptionRequest(
                name = "plan",
                trafficLimitBytes = 100L * 1024L * 1024L * 1024L,
                uploadLimitBps = 0,
                downloadLimitBps = 0,
            ),
        )
        assertTrue(
            body,
            body.contains("\"traffic_limit_bytes\":107374182400"),
        )
        assertFalse(body, body.contains("\"traffic_limit_bytes\":null"))
    }
}
