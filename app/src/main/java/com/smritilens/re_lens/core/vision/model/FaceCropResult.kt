package com.smritilens.re_lens.core.vision.model

import android.graphics.Rect

/**
 * Immutable output of cropping a single detected face from a camera frame.
 *
 * @property image The aligned face image (owned by the caller).
 * @property sourceWidth Width of the upright (rotation-corrected) frame the
 *   [DetectedFace.boundingBox] was normalized against, in pixels.
 * @property sourceHeight Height of the upright (rotation-corrected) frame, in
 *   pixels.
 * @property rotationAppliedDegrees Clockwise degrees applied to the source
 *   frame to reach upright (0, 90, 180, or 270).
 */
data class FaceCropResult(
    val image: AlignedFaceImage,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val rotationAppliedDegrees: Int
) {
    /** The region of the upright source frame that was cropped, in pixels. */
    val sourceCropRect: Rect get() = image.cropRect
}
