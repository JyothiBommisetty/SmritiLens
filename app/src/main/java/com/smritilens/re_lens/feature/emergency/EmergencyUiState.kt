package com.smritilens.re_lens.feature.emergency

sealed interface EmergencyUiState {
    data object Loading : EmergencyUiState

    data class Ready(
        val contact: EmergencyContact?
    ) : EmergencyUiState

    data class Error(
        val message: String
    ) : EmergencyUiState
}

data class EmergencyContact(
    val caregiverName: String,
    val caregiverPhone: String?
)
