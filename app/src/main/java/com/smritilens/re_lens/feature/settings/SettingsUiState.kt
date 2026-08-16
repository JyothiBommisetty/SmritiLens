package com.smritilens.re_lens.feature.settings

import com.smritilens.re_lens.core.provisioning.ModelStatusItem
import com.smritilens.re_lens.core.sync.SyncStatus

sealed interface SettingsUiState {
    data object Loading : SettingsUiState

    data class Ready(
        val models: List<ModelStatusItem>,
        val syncStatus: SyncStatus
    ) : SettingsUiState
}
