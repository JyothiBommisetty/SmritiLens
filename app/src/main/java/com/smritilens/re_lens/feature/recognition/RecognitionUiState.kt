package com.smritilens.re_lens.feature.recognition

/**
 * Screen state for the "Who is this?" recognition flow.
 *
 * Only display-safe fields are exposed — no embeddings, no snapshot paths.
 * [Recognized.personId] is carried solely for the navigation handoff into the
 * conversation flow; it is never rendered.
 */
sealed interface RecognitionUiState {
    data object PermissionRequired : RecognitionUiState
    data object LoadingCamera : RecognitionUiState
    data object CameraPreview : RecognitionUiState
    data object CameraUnavailable : RecognitionUiState
    data object Recognizing : RecognitionUiState

    data class Recognized(
        val personId: String,
        val personName: String,
        val relationship: String,
        val confidencePercent: Int,
        val matchedAngle: String
    ) : RecognitionUiState

    data class NotRecognized(
        val confidencePercent: Int,
        val reason: String
    ) : RecognitionUiState

    data class Failed(val message: String) : RecognitionUiState
}
