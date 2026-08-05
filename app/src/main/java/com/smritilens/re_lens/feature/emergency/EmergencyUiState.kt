package com.smritilens.re_lens.feature.emergency

sealed interface EmergencyUiState {
    data object Ready : EmergencyUiState
}
