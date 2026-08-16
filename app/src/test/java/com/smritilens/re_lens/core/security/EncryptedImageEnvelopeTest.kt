package com.smritilens.re_lens.core.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for the [EncryptedImageEnvelope] binary framing used by every
 * encrypted capture/recognition image: magic detection, wrap/unwrap round
 * trips, and safe rejection of malformed input.
 */
class EncryptedImageEnvelopeTest {

    private val envelope = EncryptedImageEnvelope()

    @Test
    fun wrap_unwrap_roundTripsIvAndCiphertext() {
        val iv = ByteArray(12) { it.toByte() }
        val ciphertext = byteArrayOf(1, 2, 3, 4, 5)

        val wrapped = envelope.wrap(iv, ciphertext)
        assertNotNull(wrapped)

        val unwrapped = envelope.unwrap(requireNotNull(wrapped))
        assertNotNull(unwrapped)
        assertArrayEquals(iv, unwrapped!!.iv)
        assertArrayEquals(ciphertext, unwrapped.ciphertext)
    }

    @Test
    fun wrap_writesMagicVersionAndIvLengthHeader() {
        val iv = ByteArray(12)
        val wrapped = requireNotNull(envelope.wrap(iv, byteArrayOf(9)))

        assertEquals('S'.code.toByte(), wrapped[0])
        assertEquals('L'.code.toByte(), wrapped[1])
        assertEquals('I'.code.toByte(), wrapped[2])
        assertEquals('M'.code.toByte(), wrapped[3])
        assertEquals(1, wrapped[4].toInt())
        assertEquals(12, wrapped[5].toInt() and 0xFF)
    }

    @Test
    fun isWrapped_trueForProducedEnvelope() {
        val wrapped = envelope.wrap(ByteArray(12), byteArrayOf(1))
        assertTrue(envelope.isWrapped(requireNotNull(wrapped)))
    }

    @Test
    fun isWrapped_falseForLegacyJpegBytes() {
        // JPEGs start with FF D8 FF; never with the SLIM magic.
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        assertFalse(envelope.isWrapped(jpeg))
    }

    @Test
    fun isWrapped_falseForEmptyAndShortData() {
        assertFalse(envelope.isWrapped(ByteArray(0)))
        assertFalse(envelope.isWrapped(byteArrayOf('S'.code.toByte(), 'L'.code.toByte())))
    }

    @Test
    fun unwrap_nullForZeroIvLength() {
        val data = byteArrayOf('S'.code.toByte(), 'L'.code.toByte(), 'I'.code.toByte(), 'M'.code.toByte(), 1, 0)
        assertNull(envelope.unwrap(data))
    }

    @Test
    fun unwrap_nullWhenIvLengthExceedsData() {
        val data = byteArrayOf('S'.code.toByte(), 'L'.code.toByte(), 'I'.code.toByte(), 'M'.code.toByte(), 1, 12, 1, 2)
        assertNull(envelope.unwrap(data))
    }

    @Test
    fun unwrap_nullWhenNoCiphertextRemains() {
        val iv = ByteArray(12)
        val data = envelope.wrap(iv, byteArrayOf(7))!!
            .copyOfRange(0, 18) // cut off the ciphertext byte
        assertNull(envelope.unwrap(data))
    }

    @Test
    fun wrap_nullForEmptyIv() {
        assertNull(envelope.wrap(ByteArray(0), byteArrayOf(1)))
    }

    @Test
    fun wrap_nullForOversizedIv() {
        assertNull(envelope.wrap(ByteArray(256), byteArrayOf(1)))
    }

    @Test
    fun unwrap_nullForWrongMagic() {
        val data = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 12)
        assertNull(envelope.unwrap(data))
    }
}
