package com.smritilens.re_lens.data.local.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.smritilens.re_lens.core.security.EncryptedImageEnvelope
import java.io.IOException
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/**
 * Owns the SQLCipher passphrase used to encrypt `memory_assistant.db` at rest.
 *
 * The passphrase is 32 random bytes generated once per install and never stored
 * in the clear. It is wrapped by an Android Keystore AES-256-GCM key (alias
 * `smritilens_database_key`) and the wrapped bytes are persisted in a private
 * SharedPreferences file using the same `SLIM` envelope framing as encrypted
 * capture images ([EncryptedImageEnvelope]). Because the Keystore key never
 * leaves secure hardware, the passphrase cannot be recovered without the
 * device's Keystore — clearing app data therefore irrecoverably wipes the
 * database (by design; the wrapped passphrase and the DB share the app-private
 * storage lifecycle).
 *
 * Fail-closed: any Keystore/decryption failure surfaces as an [IOException]
 * (or [IllegalStateException]) so the database is never silently opened with a
 * wrong key or silently re-encrypted with a new one.
 */
class DatabaseKeyManager(
    private val context: Context
) {

    /**
     * Returns the raw 32-byte passphrase, generating and durably persisting it
     * (wrapped by the Keystore key) on first use. SQLCipher is opened in raw-key
     * mode on every path (migration and Room's [SupportOpenHelperFactory]) with
     * exactly these bytes, so the same key always unlocks the database.
     *
     * @throws IOException when the Keystore is unavailable or persistence fails.
     */
    fun passphraseBytes(): ByteArray {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.getString(KEY_WRAPPED_PASSPHRASE, null)?.let { stored ->
            return unwrap(Base64.decode(stored, Base64.NO_WRAP))
        }

        val fresh = ByteArray(PASSPHRASE_BYTES).also { SecureRandom().nextBytes(it) }
        val wrapped = wrap(fresh)
        val stored = Base64.encodeToString(wrapped, Base64.NO_WRAP)
        val committed = prefs.edit().putString(KEY_WRAPPED_PASSPHRASE, stored).commit()
        if (!committed) {
            throw IOException("Failed to persist the wrapped database passphrase.")
        }
        return fresh
    }

    private fun wrap(secret: ByteArray): ByteArray {
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key())
            envelope.wrap(cipher.iv, cipher.doFinal(secret))
                ?: throw IOException("Database passphrase wrap produced an invalid envelope.")
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("Database passphrase wrap failed.", e)
        }
    }

    private fun unwrap(data: ByteArray): ByteArray {
        val unwrapped = envelope.unwrap(data)
            ?: throw IOException("Stored database passphrase envelope is malformed.")
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(),
                GCMParameterSpec(GCM_TAG_BITS, unwrapped.iv)
            )
            cipher.doFinal(unwrapped.ciphertext)
        } catch (e: Exception) {
            throw IOException("Stored database passphrase could not be unwrapped.", e)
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

    private val envelope = EncryptedImageEnvelope()

    private companion object {
        const val PREFS_NAME = "smritilens_secure_prefs"
        const val KEY_WRAPPED_PASSPHRASE = "db_passphrase_wrapped"
        const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val KEY_ALIAS = "smritilens_database_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val KEY_SIZE_BITS = 256
        const val GCM_TAG_BITS = 128
        const val PASSPHRASE_BYTES = 32
    }
}
