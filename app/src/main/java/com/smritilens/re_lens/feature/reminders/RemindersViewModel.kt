package com.smritilens.re_lens.feature.reminders

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class RemindersViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow<RemindersUiState>(RemindersUiState.Ready)
    val uiState: StateFlow<RemindersUiState> = _uiState.asStateFlow()
}
