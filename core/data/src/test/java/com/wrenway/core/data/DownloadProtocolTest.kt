package com.wrenway.core.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadProtocolTest {

    @Test
    fun `parses a resume content range`() {
        val range = DownloadProtocol.parseContentRange("bytes 1024-2047/4096")
        assertEquals(1024L, range?.start)
        assertEquals(2047L, range?.end)
        assertEquals(4096L, range?.total)
    }

    @Test
    fun `parses unknown total`() {
        val range = DownloadProtocol.parseContentRange("bytes 0-99/*")
        assertEquals(0L, range?.total)
    }

    @Test
    fun `rejects malformed ranges`() {
        assertNull(DownloadProtocol.parseContentRange(null))
        assertNull(DownloadProtocol.parseContentRange("bytes 0-99"))
        assertNull(DownloadProtocol.parseContentRange("items 0-99/100"))
        assertNull(DownloadProtocol.parseContentRange("bytes 0-99/unknown"))
    }
}
