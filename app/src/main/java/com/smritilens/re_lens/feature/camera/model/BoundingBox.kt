package com.smritilens.re_lens.feature.camera.model

/**
 * Immutable, normalized bounding box around a detected face.
 *
 * All values are in the 0..1 range relative to the upright (rotation-corrected)
 * input frame, so the UI can map them onto any preview size.
 */
data class BoundingBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
}
