package com.smritilens.re_lens.feature.camera

sealed interface CameraUiState {
    data object Ready : CameraUiState
}
