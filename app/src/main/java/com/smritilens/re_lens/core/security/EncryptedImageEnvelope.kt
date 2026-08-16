package com.smritilens.re_lens.core.security

/**
 * Pure-JVM framing for an encrypted image file.
 *
 * Layout (all lengths in bytes):
 *
 * ```
 *  [0..4)   magic          "SLIM"
 *  [4]      version        1
 *  [5]      ivLength       bytes of the GCM IV that follows
 *  [6..)    iv             ivLength bytes
 *  [..]     ciphertext     AES/GCM output (tag appended by the cipher)
 * ```
 *
 * The envelope only frames bytes; it never performs cryptography itself. It is
 * Android-free so the format is unit-tested on a plain JVM, and it is shared by
 * the production [ImageCipher] implementation and by the JVM tests that
 * exercise the real AES/GCM path.
 *
 * [isWrapped] is intentionally cheap (a magic comparison) so legacy plaintext
 * JPEGs — which never start with `SLIM` — are recognized without any crypto.
 */
internal class EncryptedImageEnvelope {

    /** Returns `true` when [data] begins with this envelope's magic bytes. */
    fun isWrapped(data: ByteArray): Boolean =
        data.size >= HEADER_BASE_LENGTH && isMagic(data)

    /**
     * Wraps the GCM [iv] and [ciphertext] into a single envelope. Returns
     * `null` when the IV is empty or too large to fit the one-byte length.
     */
    fun wrap(iv: ByteArray, ciphertext: ByteArray): ByteArray? {
        if (iv.isEmpty() || iv.size > MAX_IV_LENGTH) return null
        val header = ByteArray(IV_OFFSET + iv.size)
        MAGIC.copyInto(header, 0, 0, MAGIC.size)
        header[VERSION_INDEX] = FORMAT_VERSION
        header[IV_LENGTH_INDEX] = iv.size.toByte()
        iv.copyInto(header, IV_OFFSET)
        return header + ciphertext
    }

    /**
     * Unwraps [data] into its IV and ciphertext. Returns `null` when the
     * envelope header is malformed (wrong magic, bad length fields) or when
     * there is no ciphertext to decrypt.
     */
    fun unwrap(data: ByteArray): Unwrapped? {
        if (!isWrapped(data)) return null
        val ivLength = data[IV_LENGTH_INDEX].toInt() and 0xFF
        if (ivLength <= 0) return null
        val ciphertextOffset = IV_OFFSET + ivLength
        if (ciphertextOffset > data.size) return null
        val iv = data.copyOfRange(IV_OFFSET, ciphertextOffset)
        val ciphertext = data.copyOfRange(ciphertextOffset, data.size)
        if (ciphertext.isEmpty()) return null
        return Unwrapped(iv, ciphertext)
    }

    private fun isMagic(data: ByteArray): Boolean {
        for (i in MAGIC.indices) {
            if (data[i] != MAGIC[i]) return false
        }
        return true
    }

    /** The IV and ciphertext carried by an encrypted image envelope. */
    data class Unwrapped(val iv: ByteArray, val ciphertext: ByteArray)

    private companion object {
        val MAGIC: ByteArray = byteArrayOf('S'.code.toByte(), 'L'.code.toByte(), 'I'.code.toByte(), 'M'.code.toByte())
        const val FORMAT_VERSION: Byte = 1
        const val VERSION_INDEX = 4
        const val IV_LENGTH_INDEX = 5
        const val IV_OFFSET = 6
        const val HEADER_BASE_LENGTH = IV_OFFSET
        const val MAX_IV_LENGTH = 255
    }
}
