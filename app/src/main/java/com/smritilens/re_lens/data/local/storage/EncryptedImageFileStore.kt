package com.smritilens.re_lens.data.local.storage

import com.smritilens.re_lens.core.security.ImageCipher
import java.io.File
import java.io.IOException

/**
 * Pure-JVM file mechanics for encrypting capture/recognition images at rest.
 *
 * Owns the two operations [FileStorageManagerImpl] needs:
 *
 *  - [encryptInPlace] replaces a freshly-captured plaintext JPEG with its
 *    encrypted form at the same path. The plaintext is never written to the
 *    final name (the ciphertext is staged in a `.tmp` sibling and published by
 *    an atomic rename), so a crash can never leave a partial or mixed file.
 *    Failure returns `false` and leaves the original file untouched.
 *  - [readDecryptedBytes] returns the decodable image bytes for a path. Files
 *    written by this store are decrypted; **legacy plaintext files created by
 *    earlier versions are returned verbatim**, so no existing image becomes
 *    inaccessible. A tampered or unreadable encrypted file degrades to its raw
 *    on-disk bytes rather than throwing.
 *
 * No Android types are used, so the behavior is exercised in JVM unit tests
 * against a real AES/GCM [ImageCipher] implementation.
 */
internal class EncryptedImageFileStore(
    private val cipher: ImageCipher
) {

    /**
     * Encrypts the JPEG at [file] in place. Returns `true` when the file is
     * encrypted afterwards (including an already-encrypted file, which is left
     * untouched); `false` when the file is missing, unreadable, or encryption
     * fails — in which case the original bytes are preserved as-is.
     */
    fun encryptInPlace(file: File): Boolean {
        if (!file.exists() || !file.isFile) return false
        val plaintext = try {
            file.readBytes()
        } catch (e: IOException) {
            return false
        }
        if (cipher.isEncrypted(plaintext)) return true
        val encrypted = try {
            cipher.encrypt(plaintext)
        } catch (e: Exception) {
            return false
        }
        return writeAtomically(file, encrypted)
    }

    /**
     * Returns the decodable image bytes for [file], or `null` when the file is
     * missing, not a regular file, or cannot be read. Legacy plaintext files
     * come back as their raw bytes; encrypted files are decrypted first; a
     * corrupt encrypted file degrades to its raw on-disk bytes (never throws).
     */
    fun readDecryptedBytes(file: File): ByteArray? {
        if (!file.exists() || !file.isFile) return null
        val bytes = try {
            file.readBytes()
        } catch (e: IOException) {
            return null
        }
        return if (cipher.isEncrypted(bytes)) {
            cipher.decrypt(bytes) ?: bytes
        } else {
            bytes
        }
    }

    private fun writeAtomically(target: File, encrypted: ByteArray): Boolean {
        val parent = target.parentFile
        if (parent == null || (!parent.exists() && !parent.mkdirs())) return false
        val tmp = File(parent, target.name + TMP_SUFFIX)
        return try {
            tmp.writeBytes(encrypted)
            if (tmp.length() == 0L) {
                tmp.delete()
                false
            } else if (tmp.renameTo(target)) {
                true
            } else {
                tmp.delete()
                false
            }
        } catch (e: IOException) {
            tmp.delete()
            false
        }
    }

    private companion object {
        const val TMP_SUFFIX = ".tmp"
    }
}
