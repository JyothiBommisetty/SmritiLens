package com.smritilens.re_lens.feature.settings

import com.smritilens.re_lens.core.provisioning.ModelStatusItem

sealed interface SettingsUiState {
    data object Loading : SettingsUiState

    data class Ready(val models: List<ModelStatusItem>) : SettingsUiState
}
