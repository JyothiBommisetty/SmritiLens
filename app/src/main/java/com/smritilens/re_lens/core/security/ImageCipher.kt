package com.smritilens.re_lens.core.security

import java.io.IOException

/**
 * Byte-level symmetric encryption used to protect capture/recognition image
 * files at rest.
 *
 * Implementations own the on-disk envelope (any header/magic/IV framing) so
 * callers see only plaintext bytes in and plaintext bytes out. Decryption must
 * be fail-safe: [decrypt] returns `null` for data that is not encrypted by this
 * cipher or that was tampered with, and [isEncrypted] reports whether [decrypt]
 * would even be attempted.
 *
 * The interface is Android-free so the pure file mechanics in
 * [com.smritilens.re_lens.data.local.storage.EncryptedImageFileStore] can be
 * unit-tested on a plain JVM. The production implementation is backed by an
 * Android Keystore AES key (see
 * `com.smritilens.re_lens.data.local.security.KeystoreImageCipher`).
 */
interface ImageCipher {

    /**
     * Returns `true` when [data] carries this cipher's envelope header, i.e.
     * when [data] was produced by [encrypt] of this implementation.
     */
    fun isEncrypted(data: ByteArray): Boolean

    /**
     * Encrypts [plaintext] and returns the envelope bytes ready for disk.
     *
     * @throws IOException when encryption cannot be completed.
     */
    fun encrypt(plaintext: ByteArray): ByteArray

    /**
     * Decrypts [data] produced by [encrypt]. Returns `null` when [data] is not
     * encrypted by this cipher, is malformed, or failed authentication — never
     * throws.
     */
    fun decrypt(data: ByteArray): ByteArray?
}
