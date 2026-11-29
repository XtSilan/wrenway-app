package com.wrenway.proxy

/**
 * libbridge.so packs upload in the high 32 bits and download in the low 32 bits.
 * Each half is a 30-bit value with a 2-bit scale marker (0 = bytes, 1 = 1/100 KB,
 * 2 = 1/100 MB, 3 = 1/100 GB).
 */
internal object TrafficCodec {
    fun decode(packed: Long): Pair<Long, Long> {
        val upload = decodeHalf(((packed ushr 32) and 0xFFFFFFFFL).toInt())
        val download = decodeHalf((packed and 0xFFFFFFFFL).toInt())
        return upload to download
    }

    private fun decodeHalf(value: Int): Long {
        val scale = (value ushr 30) and 0x3
        val raw = (value and 0x3FFFFFFF).toLong()

        return when (scale) {
            1 -> raw * 1024L / 100
            2 -> raw * 1024L * 1024L / 100
            3 -> raw * 1024L * 1024L * 1024L / 100
            else -> raw
        }
    }
}
