package com.smritilens.re_lens.core.storage

import com.smritilens.re_lens.core.model.CaptureAngle
import java.io.File

/**
 * Single owner of the on-device file lifecycle for user-generated media.
 *
 * Every image the app persists (face-capture snapshots, recognition snapshots,
 * and in the future memory/conversation media) must be created, located and
 * deleted ONLY through this manager so that database rows and the files they
 * reference can never drift out of sync.
 *
 * ## Rules for future code
 * - Create a destination file with [createCaptureImage] / [createRecognitionImage]
 *   before invoking the camera; never build `File(...)` paths by hand.
 * - Persist the DB row (e.g. `FaceCaptureEntity`) with the returned path, and
 *   keep the file under that exact path. Deleting a DB row does NOT delete the
 *   file — call [deleteCapturesFor] / [delete] alongside any `DELETE` so no
 *   orphaned bytes are left on disk.
 * - All directories returned here are app-private (under
 *   `Context.getFilesDir()`). Never expose these paths in the UI, logs, or
 *   notification payloads.
 * - Call [deleteCapturesFor] when a person is removed (Person deletion / wizard
 *   retake) and [delete] for individual snapshots that are no longer needed.
 *
 * ## Migration note
 * The existing features (`CameraViewModel`, `RecognitionViewModel`,
 * `FaceRegistrationViewModel`) still construct their own `File` destinations
 * today. New code must use this manager; the existing call sites are expected
 * to migrate to it without changing their on-disk layout.
 */
interface FileStorageManager {

    /** App-private directory holding all face-capture images. */
    fun capturesRootDirectory(): File

    /** App-private directory holding all recognition snapshots. */
    fun recognitionDirectory(): File

    /**
     * Returns a new, unused capture image path for [personId] and
     * [captureAngle]. The parent directory is created if needed; the returned
     * file itself is not written until the camera produces the image.
     */
    fun createCaptureImage(personId: String, captureAngle: CaptureAngle): File

    /** Returns a new, unused recognition snapshot path. */
    fun createRecognitionImage(): File

    /**
     * Deletes every file under [personId]'s capture directory, then the
     * directory itself. Returns `true` when nothing is left behind; a missing
     * directory counts as success.
     */
    fun deleteCapturesFor(personId: String): Boolean

    /** Deletes [file] if it exists. Returns `false` when the delete fails. */
    fun delete(file: File): Boolean

    /**
     * Encrypts the just-captured image at [file] in place so it is protected
     * at rest. The path does not change, so previously-persisted rows keep
     * pointing at the file. Returns `true` when the file is encrypted
     * afterwards (an already-encrypted file is left untouched). Returns
     * `false` when [file] is missing or encryption fails — the original bytes
     * are preserved as-is, and the caller must treat the write as failed.
     *
     * Callers never need to know encryption details; they only call this once
     * the camera has written the plaintext JPEG to the destination returned by
     * [createCaptureImage] / [createRecognitionImage].
     */
    fun secureImage(file: File): Boolean

    /**
     * Returns the decodable image bytes for [file], or `null` when the file is
     * missing, not a regular file, or unreadable. Files secured by this
     * manager are decrypted transparently; legacy plaintext images created by
     * earlier versions are returned verbatim so no existing image becomes
     * inaccessible.
     */
    fun readImageBytes(file: File): ByteArray?
}
