package com.smritilens.re_lens.feature.people

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.domain.repository.PersonRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class PeopleViewModel @Inject constructor(
    private val personRepository: PersonRepository
) : ViewModel() {

    val uiState: StateFlow<PeopleUiState> = personRepository.observePeopleWithFaceCount()
        .map<_, PeopleUiState> { rows ->
            PeopleUiState.Content(
                people = rows.map { it.person.toPerson(it.faceAngleCount) }
            )
        }
        .catch { e ->
            if (e is kotlinx.coroutines.CancellationException) throw e
            emit(PeopleUiState.Error("Unable to load people."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PeopleUiState.Loading
        )
}