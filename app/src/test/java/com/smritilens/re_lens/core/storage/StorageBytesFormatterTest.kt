package com.smritilens.re_lens.core.storage

import org.junit.Assert.assertEquals
import org.junit.Test

/** Pure-JVM tests for [StorageBytesFormatter]. */
class StorageBytesFormatterTest {

    @Test
    fun zeroAndNegative_renderAsZeroBytes() {
        assertEquals("0 B", StorageBytesFormatter.format(0L))
        assertEquals("0 B", StorageBytesFormatter.format(-5L))
    }

    @Test
    fun bytes_renderAsInteger() {
        assertEquals("1 B", StorageBytesFormatter.format(1L))
        assertEquals("512 B", StorageBytesFormatter.format(512L))
        assertEquals("1023 B", StorageBytesFormatter.format(1023L))
    }

    @Test
    fun kilobytes_renderWithOneDecimal() {
        assertEquals("1.0 KB", StorageBytesFormatter.format(1024L))
        assertEquals("1.5 KB", StorageBytesFormatter.format(1536L))
        assertEquals("12.3 KB", StorageBytesFormatter.format(12600L))
    }

    @Test
    fun megabytes_renderWithOneDecimal() {
        assertEquals("1.0 MB", StorageBytesFormatter.format(1024L * 1024L))
        assertEquals("2.5 MB", StorageBytesFormatter.format(2621440L))
    }

    @Test
    fun gigabytes_renderWithOneDecimal() {
        val oneGig = 1024L * 1024L * 1024L
        assertEquals("1.0 GB", StorageBytesFormatter.format(oneGig))
        assertEquals("1.5 GB", StorageBytesFormatter.format((oneGig * 3L) / 2L))
    }
}
