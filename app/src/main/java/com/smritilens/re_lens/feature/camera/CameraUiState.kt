package com.smritilens.re_lens.feature.camera

import com.smritilens.re_lens.core.vision.model.DetectedFace

/**
 * UI state of the camera screen. Detection results live here (not in a separate
 * overlay state) so the screen can react to the live preview and the capture
 * flow can validate the current faces from one source of truth.
 */
data class CameraUiState(
    val cameraStatus: CameraStatus = CameraStatus.LOADING,
    val detectedFaces: List<DetectedFace> = emptyList(),
    val isFaceDetected: Boolean = false,
    val faceCount: Int = 0
) {

    /** Which phase of the camera lifecycle the screen is in. */
    enum class CameraStatus {
        PERMISSION_REQUIRED,
        LOADING,
        PREVIEW,
        UNAVAILABLE
    }
}
