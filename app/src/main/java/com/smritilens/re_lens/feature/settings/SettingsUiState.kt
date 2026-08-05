package com.smritilens.re_lens.feature.settings

sealed interface SettingsUiState {
    data object Ready : SettingsUiState
}
