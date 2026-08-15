package com.smritilens.re_lens.data.local.storage

import com.smritilens.re_lens.core.model.CaptureAngle
import java.io.File
import java.io.IOException

/**
 * Pure-JVM filesystem mechanics behind [FileStorageManagerImpl].
 *
 * Owns every on-disk image path produced by the app so creation and deletion
 * stay in one place:
 *
 *  - face captures:  `{rootDirectory}/face_captures/{personId}/{angle}_{timestamp}.jpg`
 *  - recognition:    `{rootDirectory}/recognition_captures/recognition_{timestamp}.jpg`
 *
 * The layout intentionally matches the paths that were previously built by
 * hand in `CameraViewModel` / `RecognitionViewModel`, so moving call sites to
 * this class does not change any on-disk location. All operations are
 * best-effort: a failed delete returns `false` and never throws; a missing
 * directory counts as a successful cleanup.
 *
 * No Android types are used here so the behavior can be tested on a plain JVM.
 */
internal class CaptureFileOperations(
    private val rootDirectory: File
) {

    /** App-private directory holding all face-capture images (created if needed). */
    fun capturesRootDirectory(): File =
        File(rootDirectory, CAPTURES_DIRECTORY).apply { mkdirs() }

    /** App-private directory holding all recognition snapshots (created if needed). */
    fun recognitionDirectory(): File =
        File(rootDirectory, RECOGNITION_DIRECTORY).apply { mkdirs() }

    /**
     * Returns a new, unused capture image path for [personId] and
     * [captureAngle]. The parent directory is created if needed; the returned
     * file itself is not written until the camera produces the image.
     *
     * @throws IOException when the capture directory cannot be created.
     */
    fun createCaptureImage(personId: String, captureAngle: CaptureAngle): File {
        val personDirectory = File(capturesRootDirectory(), personId)
        if (!personDirectory.exists() && !personDirectory.mkdirs()) {
            throw IOException("Could not create capture directory: $personDirectory")
        }
        return File(personDirectory, "${captureAngle.name}_${System.currentTimeMillis()}.jpg")
    }

    /** Returns a new, unused recognition snapshot path. */
    fun createRecognitionImage(): File =
        File(recognitionDirectory(), "recognition_${System.currentTimeMillis()}.jpg")

    /**
     * Deletes every file under [personId]'s capture directory, then the
     * directory itself. Returns `true` when nothing is left behind; a missing
     * directory counts as success.
     */
    fun deleteCapturesFor(personId: String): Boolean {
        val personDirectory = File(capturesRootDirectory(), personId)
        if (!personDirectory.exists()) return true
        val childrenDeleted = personDirectory.listFiles()?.all { it.delete() } ?: true
        return childrenDeleted && personDirectory.delete()
    }

    /** Deletes [file] if it exists. Returns `false` when the delete fails. */
    fun delete(file: File): Boolean =
        file.exists() && file.delete()

    private companion object {
        const val CAPTURES_DIRECTORY = "face_captures"
        const val RECOGNITION_DIRECTORY = "recognition_captures"
    }
}
