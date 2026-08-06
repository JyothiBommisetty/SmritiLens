package com.smritilens.re_lens.feature.people

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@HiltViewModel
class RegisterPersonViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterPersonUiState())
    val uiState: StateFlow<RegisterPersonUiState> = _uiState.asStateFlow()

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value) }
    }

    fun onRelationshipChange(value: String) {
        _uiState.update { it.copy(relationship = value) }
    }

    fun onNotesChange(value: String) {
        _uiState.update { it.copy(notes = value) }
    }

    fun onSubmit() {
        _uiState.update { it.copy(isSubmitted = true) }
    }
}
