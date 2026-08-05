package com.smritilens.re_lens.feature.memory

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class MemoryViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow<MemoryUiState>(MemoryUiState.Ready)
    val uiState: StateFlow<MemoryUiState> = _uiState.asStateFlow()
}
