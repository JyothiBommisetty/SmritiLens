package com.smritilens.re_lens.data.local.storage

import android.content.Context
import com.smritilens.re_lens.core.model.CaptureAngle
import com.smritilens.re_lens.core.storage.FileStorageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Default [FileStorageManager] backed by the app-private files directory.
 *
 * The on-disk layout intentionally matches the paths already in use by
 * `CameraViewModel` (`filesDir/face_captures/{personId}/{angle}_{ts}.jpg`) and
 * `RecognitionViewModel` (`filesDir/recognition_captures/recognition_{ts}.jpg`)
 * so a later migration of those call sites does not change the layout.
 */
@Singleton
class FileStorageManagerImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : FileStorageManager {

    override fun capturesRootDirectory(): File =
        File(context.filesDir, CAPTURES_DIRECTORY).apply { mkdirs() }

    override fun recognitionDirectory(): File =
        File(context.filesDir, RECOGNITION_DIRECTORY).apply { mkdirs() }

    override fun createCaptureImage(personId: String, captureAngle: CaptureAngle): File {
        val personDirectory = File(capturesRootDirectory(), personId)
        if (!personDirectory.exists() && !personDirectory.mkdirs()) {
            throw IOException("Could not create capture directory: $personDirectory")
        }
        return File(personDirectory, "${captureAngle.name}_${System.currentTimeMillis()}.jpg")
    }

    override fun createRecognitionImage(): File =
        File(recognitionDirectory(), "recognition_${System.currentTimeMillis()}.jpg")

    override fun deleteCapturesFor(personId: String): Boolean {
        val personDirectory = File(capturesRootDirectory(), personId)
        if (!personDirectory.exists()) return true
        val childrenDeleted = personDirectory.listFiles()?.all { it.delete() } ?: true
        return childrenDeleted && personDirectory.delete()
    }

    override fun delete(file: File): Boolean =
        file.exists() && file.delete()

    private companion object {
        const val CAPTURES_DIRECTORY = "face_captures"
        const val RECOGNITION_DIRECTORY = "recognition_captures"
    }
}
