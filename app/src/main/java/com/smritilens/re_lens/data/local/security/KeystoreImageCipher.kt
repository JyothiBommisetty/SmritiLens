package com.smritilens.re_lens.data.local.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.smritilens.re_lens.core.security.EncryptedImageEnvelope
import com.smritilens.re_lens.core.security.ImageCipher
import java.io.IOException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Production [ImageCipher]: AES-256-GCM keyed by an Android Keystore-backed
 * key, so the key material never leaves the secure hardware and is never stored
 * in app storage.
 *
 * The key is generated on first use and reused afterwards. It requires no user
 * authentication (encryption happens in background recognition/capture flows),
 * is not invalidated by biometric enrollment changes, and lives for the life of
 * the app installation — matching the lifetime of the image files it protects.
 * If the keystore is ever unavailable or a key cannot be created, [encrypt]
 * fails with an [IOException] so the caller can abort the write instead of
 * silently persisting plaintext.
 *
 * The byte framing ([EncryptedImageEnvelope]) is pure JVM and unit-tested; the
 * keystore + cipher glue here is thin and requires on-device verification.
 */
@Singleton
class KeystoreImageCipher @Inject constructor() : ImageCipher {

    private val envelope = EncryptedImageEnvelope()

    override fun isEncrypted(data: ByteArray): Boolean =
        envelope.isWrapped(data)

    override fun encrypt(plaintext: ByteArray): ByteArray {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plaintext)
            envelope.wrap(iv, ciphertext)
                ?: throw IOException("Image encryption produced an invalid envelope.")
        } catch (e: Exception) {
            if (e is IOException) throw e
            throw IOException("Image encryption failed.", e)
        }
    }

    override fun decrypt(data: ByteArray): ByteArray? {
        val unwrapped = envelope.unwrap(data) ?: return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(),
                GCMParameterSpec(GCM_TAG_BITS, unwrapped.iv)
            )
            cipher.doFinal(unwrapped.ciphertext)
        } catch (e: Exception) {
            null
        }
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(KEY_SIZE_BITS)
                .setRandomizedEncryptionRequired(true)
                .setInvalidatedByBiometricEnrollment(false)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val KEY_ALIAS = "smritilens_capture_image_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_SIZE_BITS = 256
        const val GCM_TAG_BITS = 128
    }
}
