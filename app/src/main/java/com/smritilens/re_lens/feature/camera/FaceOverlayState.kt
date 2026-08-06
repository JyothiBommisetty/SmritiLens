package com.smritilens.re_lens.feature.camera

import com.smritilens.re_lens.feature.camera.model.DetectedFace

/**
 * UI state for the face-detection overlay drawn on top of the camera preview.
 * Holds only immutable detection results — no business logic.
 */
data class FaceOverlayState(
    val detectedFaces: List<DetectedFace> = emptyList()
)
