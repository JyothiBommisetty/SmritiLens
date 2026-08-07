package com.smritilens.re_lens.core.vision.model

import android.graphics.Bitmap
import android.graphics.Rect

/**
 * A face cropped out of a camera frame and aligned to upright.
 *
 * The bitmap is square, un-mirrored, and oriented so the face is upright
 * relative to the device — the orientation `FaceNet`-style models expect. It is
 * owned by the caller: whoever receives an [AlignedFaceImage] is responsible
 * for [recycling][Bitmap.recycle] the bitmap once it is no longer needed.
 *
 * @property bitmap The cropped, resized, upright face image.
 * @property width The bitmap width in pixels (equals `bitmap.width`).
 * @property height The bitmap height in pixels (equals `bitmap.height`).
 * @property rotationApplied Clockwise degrees applied to the source frame to
 *   reach upright (0, 90, 180, or 270). Zero means the source was already
 *   upright and no rotation was applied.
 * @property cropRect The region of the upright source frame that was extracted,
 *   in upright-frame pixels.
 */
data class AlignedFaceImage(
    val bitmap: Bitmap,
    val width: Int,
    val height: Int,
    val rotationApplied: Float,
    val cropRect: Rect
)
