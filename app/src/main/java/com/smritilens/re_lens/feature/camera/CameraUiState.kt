package com.smritilens.re_lens.feature.camera

sealed interface CameraUiState {
    data object PermissionRequired : CameraUiState
    data object LoadingCamera : CameraUiState
    data object CameraPreview : CameraUiState
    data object CameraUnavailable : CameraUiState
}
