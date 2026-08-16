package com.smritilens.re_lens.feature.faceRegistration

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/**
 * Target edge length used when decoding a captured face photo for the preview
 * tiles. Capture images come straight from the camera and can be several
 * megapixels; the tile itself is only 72dp, so each photo is downsampled to a
 * power-of-two sample that keeps the smaller edge at least this many pixels.
 */
internal const val CAPTURE_THUMBNAIL_TARGET_SIZE = 256

/**
 * Decodes [bytes] downsampled so its smaller edge is at least [targetSize]
 * pixels. Returns `null` when the bytes are empty or not a decodable image —
 * the caller renders its placeholder then. The bytes are expected to already
 * be decrypted (see `FileStorageManager.readImageBytes`); this function only
 * performs image decoding.
 */
internal fun decodeCaptureThumbnail(bytes: ByteArray, targetSize: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    val sampleSize = thumbnailSampleSize(bounds.outWidth, bounds.outHeight, targetSize)
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

/**
 * Pure power-of-two downsampling factor for [thumbnailSampleSize]: the largest
 * 2^n such that halving both dimensions n times keeps the smaller edge
 * `>= targetSize`. Returns 1 (no downsampling) for small sources or invalid
 * input.
 */
internal fun thumbnailSampleSize(
    sourceWidth: Int,
    sourceHeight: Int,
    targetSize: Int
): Int {
    if (targetSize <= 0 || sourceWidth <= 0 || sourceHeight <= 0) return 1
    var sample = 1
    var width = sourceWidth
    var height = sourceHeight
    while (width / 2 >= targetSize && height / 2 >= targetSize) {
        width /= 2
        height /= 2
        sample *= 2
    }
    return sample
}
