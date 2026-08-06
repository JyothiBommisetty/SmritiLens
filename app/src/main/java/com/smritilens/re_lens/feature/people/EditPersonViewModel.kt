package com.smritilens.re_lens.feature.people

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@HiltViewModel
class EditPersonViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val personId: String = savedStateHandle[KEY_PERSON_ID] ?: ""

    private val samplePerson: Person =
        SAMPLE_PEOPLE.firstOrNull { it.id == personId } ?: SAMPLE_PEOPLE.first()

    private val _uiState = MutableStateFlow(
        EditPersonUiState(
            personId = samplePerson.id,
            name = samplePerson.name,
            relationship = samplePerson.relationship,
            notes = samplePerson.notes.orEmpty()
        )
    )
    val uiState: StateFlow<EditPersonUiState> = _uiState.asStateFlow()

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

    private companion object {
        const val KEY_PERSON_ID = "personId"
    }
}
