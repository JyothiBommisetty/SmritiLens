package com.smritilens.re_lens.feature.memory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.domain.repository.MemoryRepository
import com.smritilens.re_lens.domain.repository.PersonRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Drives the memory detail screen. Reads the persisted memory through
 * [MemoryRepository.getById] (never the search engine — detail retrieval is a
 * direct lookup, not a search) and resolves the associated person's name
 * through [PersonRepository] best-effort.
 *
 * ## State semantics
 *
 * - `getById` returning `null` → [MemoryDetailUiState.NotFound] (safe empty
 *   state, no crash when a memory was deleted after navigation).
 * - A non-cancellation repository failure → [MemoryDetailUiState.Error] with a
 *   safe user-facing message; internal details never reach the UI.
 * - [CancellationException] propagates per project convention.
 * - A person-lookup failure is swallowed (returning `null`) so it can never
 *   turn a loaded memory into an error state; the UI falls back to
 *   [MemoryDetailMapper.UNKNOWN_PERSON_TEXT].
 */
@HiltViewModel
class MemoryDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val memoryRepository: MemoryRepository,
    private val personRepository: PersonRepository
) : ViewModel() {

    private val memoryId: String = savedStateHandle[KEY_MEMORY_ID] ?: ""

    private val _uiState = MutableStateFlow<MemoryDetailUiState>(MemoryDetailUiState.Loading)
    val uiState: StateFlow<MemoryDetailUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            try {
                val memory = memoryRepository.getById(memoryId)
                if (memory == null) {
                    _uiState.value = MemoryDetailUiState.NotFound
                    return@launch
                }
                val personName = resolvePersonName(memory.personId)
                _uiState.value = MemoryDetailUiState.Content(
                    item = MemoryDetailMapper.toDetailItem(
                        memory = memory,
                        personName = personName,
                        today = LocalDate.now()
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = MemoryDetailUiState.Error(message = UNABLE_TO_LOAD_MESSAGE)
            }
        }
    }

    /** Best-effort person name resolution; failures degrade to `null` (never an error state). */
    private suspend fun resolvePersonName(personId: String?): String? {
        if (personId == null) return null
        return try {
            personRepository.getPerson(personId)?.name
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    private companion object {
        const val KEY_MEMORY_ID = "memoryId"
        const val UNABLE_TO_LOAD_MESSAGE = "Unable to load this memory right now."
    }
}
