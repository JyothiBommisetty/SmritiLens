package com.smritilens.re_lens.feature.faceRegistration

sealed interface FaceRegistrationUiState {
    data class Capture(
        val personId: String,
        val personName: String,
        val currentStep: FaceCaptureStep,
        val stepNumber: Int,
        val totalSteps: Int,
        val progress: CaptureProgress
    ) : FaceRegistrationUiState

    data class Preview(
        val personName: String,
        val previewItems: List<CapturePreviewItem>,
        val progress: CaptureProgress
    ) : FaceRegistrationUiState
}

/** One reviewable capture in the wizard preview: the angle and its persisted
 *  image path (`null` when the file is unavailable — the tile then falls back
 *  to the placeholder). */
data class CapturePreviewItem(
    val step: FaceCaptureStep,
    val imagePath: String?
)
