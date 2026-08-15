package com.smritilens.re_lens.feature.people

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.storage.FileStorageManager
import com.smritilens.re_lens.domain.repository.FaceCaptureRepository
import com.smritilens.re_lens.domain.repository.MemoryRepository
import com.smritilens.re_lens.domain.repository.PersonRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class PersonDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val personRepository: PersonRepository,
    private val faceCaptureRepository: FaceCaptureRepository,
    private val memoryRepository: MemoryRepository,
    private val fileStorageManager: FileStorageManager
) : ViewModel() {

    private val personId: String = savedStateHandle[KEY_PERSON_ID] ?: ""

    private val _isDeleted = MutableSharedFlow<Unit>()
    val isDeleted: MutableSharedFlow<Unit> = _isDeleted

    val uiState: StateFlow<PersonDetailUiState> = combine(
        personRepository.observePerson(personId),
        faceCaptureRepository.observeByPersonId(personId),
        memoryRepository.observeByPersonId(personId)
    ) { person, captures, memories ->
        PersonDetailUiState(
            person = person?.toPerson(captures.size),
            memories = memories
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PersonDetailUiState(person = null)
    )

    fun delete() {
        viewModelScope.launch {
            personRepository.getPerson(personId)?.let { person ->
                // Free the person's on-disk images alongside the database rows:
                // wizard captures live under face_captures/{personId}/, while a
                // promoted unknown-person snapshot can live under
                // recognition_captures/, so both are removed here.
                fileStorageManager.deleteCapturesFor(personId)
                person.snapshotPath?.let { path ->
                    fileStorageManager.delete(File(path))
                }
                personRepository.delete(person)
                _isDeleted.emit(Unit)
            }
        }
    }

    private companion object {
        const val KEY_PERSON_ID = "personId"
    }
}