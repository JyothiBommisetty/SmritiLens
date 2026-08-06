package com.smritilens.re_lens.feature.people

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@HiltViewModel
class PersonDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val personId: String = savedStateHandle[KEY_PERSON_ID] ?: ""

    private val _uiState = MutableStateFlow(PersonDetailUiState(person = findPerson(personId)))
    val uiState: StateFlow<PersonDetailUiState> = _uiState.asStateFlow()

    private fun findPerson(id: String): Person =
        SAMPLE_PEOPLE.firstOrNull { it.id == id } ?: SAMPLE_PEOPLE.first()

    private companion object {
        const val KEY_PERSON_ID = "personId"
    }
}
