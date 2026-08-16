package com.smritilens.re_lens.core.ai.impl

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.smritilens.re_lens.core.storage.FileStorageManager
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Converts an image snapshot into the float tensor expected by the FaceNet
 * model: a `[1, INPUT_SIZE, INPUT_SIZE, 3]` buffer with RGB channels
 * normalized to `[-1, 1]` (standard FaceNet preprocessing).
 *
 * The face region is not yet cropped here — the snapshot is center-cropped
 * to a square and scaled. Face cropping/localization is a recognition-stage
 * concern and intentionally kept out of the embedding pipeline for now.
 *
 * Snapshot bytes are read through [FileStorageManager], which decrypts
 * at-rest-encrypted capture/recognition images and transparently returns
 * legacy plaintext files, so the embedding pipeline needs no knowledge of the
 * file format used on disk.
 */
@Singleton
class FacePreprocessor @Inject constructor(
    private val fileStorageManager: FileStorageManager
) {

    private val inputSize: Int = FaceModelLoader.INPUT_SIZE

    /**
     * Decodes [snapshotPath] and returns its normalized tensor buffer, or
     * `null` when the file cannot be decoded as an image.
     */
    fun preprocess(snapshotPath: String): ByteBuffer? {
        val bitmap = decode(snapshotPath) ?: return null
        return try {
            val square = centerCrop(bitmap)
            val scaled = Bitmap.createScaledBitmap(square, inputSize, inputSize, true)
            toNormalizedBuffer(scaled)
        } finally {
            bitmap.recycle()
        }
    }

    private fun decode(snapshotPath: String): Bitmap? {
        val bytes = fileStorageManager.readImageBytes(File(snapshotPath)) ?: return null
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    /** Center-crops [bitmap] to the largest centered square. */
    private fun centerCrop(bitmap: Bitmap): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val side = minOf(w, h)
        val left = (w - side) / 2
        val top = (h - side) / 2
        if (left == 0 && top == 0 && w == h) return bitmap
        return Bitmap.createBitmap(bitmap, left, top, side, side)
    }

    private fun toNormalizedBuffer(bitmap: Bitmap): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(
            inputSize * inputSize * RGB_CHANNELS * BYTES_PER_FLOAT
        ).order(ByteOrder.nativeOrder())
        val pixels = IntArray(inputSize * inputSize)
        bitmap.getPixels(pixels, 0, inputSize, 0, 0, inputSize, inputSize)
        for (pixel in pixels) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            buffer.putFloat((r / 127.5f) - 1f)
            buffer.putFloat((g / 127.5f) - 1f)
            buffer.putFloat((b / 127.5f) - 1f)
        }
        return buffer
    }

    private companion object {
        const val RGB_CHANNELS = 3
        const val BYTES_PER_FLOAT = 4
    }
}