package com.smritilens.re_lens.core.vision

import androidx.camera.core.ImageProxy
import com.smritilens.re_lens.core.vision.model.DetectedFace

/**
 * Detects faces in a camera frame.
 *
 * This is the single detection boundary: it knows nothing about repositories,
 * Room, FaceNet, recognition, or UI. Implementations must be safe to call from
 * a background coroutine and must never block the main thread. The engine must
 * not close the supplied [ImageProxy] — closing is the caller's
 * (`FrameAnalyzer`) responsibility so buffers are always recycled.
 */
interface FaceDetectionEngine {

    /** Runs face detection on [imageProxy] and returns immutable models. */
    suspend fun detect(imageProxy: ImageProxy): List<DetectedFace>

    /** Releases engine resources. Safe to call when already closed. */
    fun close()
}
