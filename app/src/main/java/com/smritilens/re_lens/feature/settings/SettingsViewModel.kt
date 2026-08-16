package com.smritilens.re_lens.feature.settings

import androidx.lifecycle.ViewModel
import com.smritilens.re_lens.core.provisioning.ModelStatusProvider
import com.smritilens.re_lens.core.sync.SyncStatusStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val modelStatusProvider: ModelStatusProvider,
    private val syncStatusStore: SyncStatusStore
) : ViewModel() {

    private val _uiState = MutableStateFlow<SettingsUiState>(SettingsUiState.Loading)
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        _uiState.value = SettingsUiState.Ready(
            models = modelStatusProvider.snapshot(),
            syncStatus = syncStatusStore.snapshot()
        )
    }
}
