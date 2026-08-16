package com.smritilens.re_lens.data.local.storage

import android.content.Context
import com.smritilens.re_lens.core.model.CaptureAngle
import com.smritilens.re_lens.core.security.ImageCipher
import com.smritilens.re_lens.core.storage.FileStorageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Default [FileStorageManager] backed by the app-private files directory.
 *
 * The on-disk layout intentionally matches the paths already in use by
 * `CameraViewModel` (`filesDir/face_captures/{personId}/{angle}_{ts}.jpg`) and
 * `RecognitionViewModel` (`filesDir/recognition_captures/recognition_{ts}.jpg`)
 * so a later migration of those call sites does not change the layout.
 *
 * All filesystem mechanics live in [CaptureFileOperations], which is pure JVM
 * (no Android types) so the create/delete behavior can be unit-tested without
 * an Android runtime. At-rest encryption of capture/recognition images lives
 * in [EncryptedImageFileStore] (pure JVM, backed by the injected [ImageCipher]
 * whose production form uses an Android Keystore key); encryption is applied
 * via [secureImage] after the camera writes each JPEG, and reads transparently
 * decrypt via [readImageBytes] while still returning legacy plaintext files
 * verbatim.
 */
@Singleton
class FileStorageManagerImpl @Inject constructor(
    @ApplicationContext context: Context,
    imageCipher: ImageCipher
) : FileStorageManager {

    private val operations = CaptureFileOperations(context.filesDir)
    private val encryptedImages = EncryptedImageFileStore(imageCipher)

    override fun capturesRootDirectory(): File =
        operations.capturesRootDirectory()

    override fun recognitionDirectory(): File =
        operations.recognitionDirectory()

    override fun createCaptureImage(personId: String, captureAngle: CaptureAngle): File =
        operations.createCaptureImage(personId, captureAngle)

    override fun createRecognitionImage(): File =
        operations.createRecognitionImage()

    override fun deleteCapturesFor(personId: String): Boolean =
        operations.deleteCapturesFor(personId)

    override fun delete(file: File): Boolean =
        operations.delete(file)

    override fun secureImage(file: File): Boolean =
        encryptedImages.encryptInPlace(file)

    override fun readImageBytes(file: File): ByteArray? =
        encryptedImages.readDecryptedBytes(file)
}
