package com.wrenway.proxy

import org.junit.Assert.assertEquals
import org.junit.Test

class TrafficCodecTest {
    @Test
    fun decodesByteScale() {
        val packed = pack(upload = 512L, download = 1024L)
        assertEquals(512L to 1024L, TrafficCodec.decode(packed))
    }

    @Test
    fun decodesKilobyteScale() {
        val bytes = 2048L
        val half = ((bytes * 100 / 1024) or (1L shl 30))
        val packed = (half shl 32) or half
        assertEquals(bytes to bytes, TrafficCodec.decode(packed))
    }

    @Test
    fun decodesMegabyteScale() {
        val bytes = 5L * 1024 * 1024
        val half = ((bytes * 100 / (1024 * 1024)) or (2L shl 30))
        val packed = (half shl 32) or half
        assertEquals(bytes to bytes, TrafficCodec.decode(packed))
    }

    @Test
    fun decodesGigabyteScale() {
        val bytes = 3L * 1024 * 1024 * 1024
        val half = ((bytes * 100 / (1024L * 1024 * 1024)) or (3L shl 30))
        val packed = (half shl 32) or half
        assertEquals(bytes to bytes, TrafficCodec.decode(packed))
    }

    private fun pack(upload: Long, download: Long): Long =
        (upload shl 32) or download
}
