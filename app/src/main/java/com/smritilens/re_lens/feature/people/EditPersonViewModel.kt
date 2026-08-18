package com.smritilens.re_lens.feature.people

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.domain.repository.PersonRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class EditPersonViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val personRepository: PersonRepository
) : ViewModel() {

    private val personId: String = savedStateHandle[KEY_PERSON_ID] ?: ""

    private val _uiState = MutableStateFlow(EditPersonUiState(personId = personId))
    val uiState: StateFlow<EditPersonUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                personRepository.getPerson(personId)?.let { person ->
                    _uiState.update {
                        it.copy(
                            name = person.name,
                            relationship = person.relationship,
                            notes = person.notes.orEmpty()
                        )
                    }
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _uiState.update { it.copy(errorMessage = "Could not load person details.") }
            }
        }
    }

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
                personRepository.getPerson(personId)?.let { person ->
                    personRepository.update(
                        person.copy(
                            name = state.name.trim(),
                            relationship = state.relationship.trim(),
                            notes = state.notes.trim().takeIf { it.isNotBlank() },
                            updatedAt = LocalDateTime.now()
                        )
                    )
                }
                _uiState.update { it.copy(isSaving = false, isSaved = true) }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _uiState.update { it.copy(isSaving = false, errorMessage = "Could not save changes. Please try again.") }
            }
        }
    }

    private companion object {
        const val KEY_PERSON_ID = "personId"
    }
}