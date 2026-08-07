package com.smritilens.re_lens.core.vision

import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.smritilens.re_lens.core.vision.model.DetectedFace
import com.smritilens.re_lens.core.vision.model.FaceCropResult

/**
 * Crops a single detected face out of a camera frame and aligns it to upright.
 *
 * This is the cropping boundary: it knows nothing about repositories, Room,
 * recognition, FaceNet inference, or UI. It only turns a frame + a detected
 * face into an upright, normalized face image.
 *
 * Contract:
 * - Must run on a background thread and never block the main thread (the
 *   implementation switches to `Dispatchers.Default`).
 * - Must not close the supplied [ImageProxy] — the caller owns it and its
 *   buffer lifecycle. The returned bitmap is owned by the caller.
 * - Failures are reported as [FaceCropException] with a typed [FaceCropException.Type].
 */
interface FaceCropper {

    /**
     * Crops [detectedFace] from [imageProxy] and returns the aligned face.
     *
     * The returned bitmap is square (the FaceNet input size), upright, and
     * un-mirrored. Call it once per detected face; each call allocates and
     * recycles its own intermediate bitmaps.
     */
    @ExperimentalGetImage
    suspend fun crop(imageProxy: ImageProxy, detectedFace: DetectedFace): FaceCropResult
}
