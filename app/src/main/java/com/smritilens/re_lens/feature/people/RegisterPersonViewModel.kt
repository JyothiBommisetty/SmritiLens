package com.smritilens.re_lens.feature.people

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.data.local.entity.PersonEntity
import com.smritilens.re_lens.domain.repository.PersonRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class RegisterPersonViewModel @Inject constructor(
    private val personRepository: PersonRepository
) : ViewModel() {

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
        val state = _uiState.value
        if (!state.isFormValid) {
            _uiState.update { it.copy(isSubmitted = true) }
            return
        }
        if (state.isSaving) return

        _uiState.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            try {
                val now = LocalDateTime.now()
                personRepository.insert(
                    PersonEntity(
                        personId = UUID.randomUUID().toString(),
                        name = state.name.trim(),
                        relationship = state.relationship.trim(),
                        notes = state.notes.trim().takeIf { it.isNotBlank() },
                        snapshotPath = null,
                        highestConfidenceScore = null,
                        isApprovedByCaregiver = false,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _uiState.update { it.copy(isSaving = false, errorMessage = "Could not save person. Please try again.") }
            }
        }
    }
}