package com.smritilens.re_lens.feature.conversation

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class ConversationViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow<ConversationUiState>(ConversationUiState.Ready)
    val uiState: StateFlow<ConversationUiState> = _uiState.asStateFlow()
}
