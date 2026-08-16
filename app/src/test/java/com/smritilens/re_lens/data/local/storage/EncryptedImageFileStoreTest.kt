package com.smritilens.re_lens.data.local.storage

import com.smritilens.re_lens.core.security.EncryptedImageEnvelope
import com.smritilens.re_lens.core.security.ImageCipher
import java.io.File
import java.io.IOException
import java.nio.file.Files
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Pure-JVM tests for [EncryptedImageFileStore], exercised against a real
 * AES/GCM cipher (in-memory key, no Android Keystore) so the full
 * encrypt-on-disk / decrypt-on-read path is verified on the JVM. These tests
 * cover the mandated behaviors: legacy plaintext stays readable, encrypted
 * files decrypt transparently, encryption is idempotent and atomic, failures
 * leave originals intact, and missing/corrupt files fail safely.
 */
class EncryptedImageFileStoreTest {

    private lateinit var root: File
    private lateinit var cipher: JvmGcmImageCipher

    @Before
    fun setUp() {
        root = Files.createTempDirectory("encrypted_image_store").toFile()
        cipher = JvmGcmImageCipher(AES_KEY)
    }

    private fun store(): EncryptedImageFileStore = EncryptedImageFileStore(cipher)

    @Test
    fun encryptInPlace_replacesPlaintextAndReadDecrypts() {
        val file = File(root, "capture.jpg")
        file.writeBytes(JPEG_BYTES)

        assertTrue(store().encryptInPlace(file))
        assertFalse("plaintext JPEG must not remain on disk", bytesEqual(file.readBytes(), JPEG_BYTES))
        assertArrayEquals(JPEG_BYTES, requireNotNull(store().readDecryptedBytes(file)))
    }

    @Test
    fun encryptInPlace_isIdempotent() {
        val file = File(root, "capture.jpg")
        file.writeBytes(JPEG_BYTES)
        val store = store()

        assertTrue(store.encryptInPlace(file))
        assertTrue(store.encryptInPlace(file))
        assertArrayEquals(JPEG_BYTES, requireNotNull(store.readDecryptedBytes(file)))
    }

    @Test
    fun encryptInPlace_missingFile_returnsFalse() {
        assertFalse(store().encryptInPlace(File(root, "absent.jpg")))
    }

    @Test
    fun encryptInPlace_encryptionFailure_leavesOriginalIntact() {
        val file = File(root, "capture.jpg")
        file.writeBytes(JPEG_BYTES)
        val failing = EncryptedImageFileStore(FailingEncryptCipher(cipher))

        assertFalse(failing.encryptInPlace(file))
        // The failed write must not disturb the original bytes or leave a .tmp.
        assertArrayEquals(JPEG_BYTES, file.readBytes())
        assertNull(File(root, "capture.jpg.tmp").let { it.takeIf { it.exists() } })
        assertArrayEquals(JPEG_BYTES, requireNotNull(store().readDecryptedBytes(file)))
    }

    @Test
    fun encryptInPlace_leavesNoTmpFiles() {
        val file = File(root, "capture.jpg")
        file.writeBytes(JPEG_BYTES)

        assertTrue(store().encryptInPlace(file))

        val leftovers = root.listFiles().orEmpty().filter { it.name.endsWith(".tmp") }
        assertTrue("no .tmp siblings may remain", leftovers.isEmpty())
    }

    @Test
    fun readDecryptedBytes_legacyPlaintext_returnsRawBytes() {
        val file = File(root, "legacy.jpg")
        file.writeBytes(JPEG_BYTES)

        assertArrayEquals(JPEG_BYTES, requireNotNull(store().readDecryptedBytes(file)))
    }

    @Test
    fun readDecryptedBytes_missingFile_returnsNull() {
        assertNull(store().readDecryptedBytes(File(root, "absent.jpg")))
    }

    @Test
    fun readDecryptedBytes_directory_returnsNull() {
        val dir = File(root, "dir")
        assertTrue(dir.mkdir())

        assertNull(store().readDecryptedBytes(dir))
    }

    @Test
    fun readDecryptedBytes_corruptEncrypted_returnsRawBytesSafely() {
        val file = File(root, "corrupt.jpg")
        file.writeBytes(requireNotNull(cipher.encrypt(JPEG_BYTES)))
        // Flip a byte inside the ciphertext so GCM authentication must fail.
        val raw = file.readBytes()
        val corrupted = raw.copyOf()
        corrupted[corrupted.size - 3] = (corrupted[corrupted.size - 3].toInt() xor 0x01).toByte()
        file.writeBytes(corrupted)

        assertTrue(cipher.isEncrypted(corrupted))
        val result = store().readDecryptedBytes(file)
        // Degrades to the on-disk bytes (never throws, never returns null for
        // a readable file); those bytes fail image decode upstream -> placeholder.
        assertNotNull(result)
        assertArrayEquals(corrupted, result)
    }

    private fun bytesEqual(a: ByteArray, b: ByteArray): Boolean = a.contentEquals(b)

    private companion object {
        // A valid JPEG SOI marker + a few bytes; never begins with the SLIM magic.
        val JPEG_BYTES = byteArrayOf(
            0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(),
            0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01
        )
        val AES_KEY: SecretKey =
            SecretKeySpec(ByteArray(16) { it.toByte() }, "AES")
    }

    /** Real AES/GCM cipher using an in-memory key + the shared envelope. */
    private class JvmGcmImageCipher(private val key: SecretKey) : ImageCipher {
        private val envelope = EncryptedImageEnvelope()

        override fun isEncrypted(data: ByteArray): Boolean = envelope.isWrapped(data)

        override fun encrypt(plaintext: ByteArray): ByteArray {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            return requireNotNull(envelope.wrap(cipher.iv, cipher.doFinal(plaintext)))
        }

        override fun decrypt(data: ByteArray): ByteArray? {
            val unwrapped = envelope.unwrap(data) ?: return null
            return try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, unwrapped.iv))
                cipher.doFinal(unwrapped.ciphertext)
            } catch (e: Exception) {
                null
            }
        }
    }

    /** Cipher whose [ImageCipher.encrypt] always fails (e.g. keystore loss). */
    private class FailingEncryptCipher(private val delegate: ImageCipher) : ImageCipher {
        override fun isEncrypted(data: ByteArray): Boolean = delegate.isEncrypted(data)

        override fun encrypt(plaintext: ByteArray): ByteArray =
            throw IOException("keystore unavailable")

        override fun decrypt(data: ByteArray): ByteArray? = null
    }
}
