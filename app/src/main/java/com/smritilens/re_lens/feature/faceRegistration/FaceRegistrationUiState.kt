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
        val capturedSteps: List<FaceCaptureStep>,
        val progress: CaptureProgress
    ) : FaceRegistrationUiState
}
