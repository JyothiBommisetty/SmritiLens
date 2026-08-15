package com.smritilens.re_lens.feature.unknownPeople

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.model.CaregiverStatus
import com.smritilens.re_lens.core.storage.FileStorageManager
import com.smritilens.re_lens.domain.repository.UnknownPersonRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Drives the caregiver review queue from [UnknownPersonRepository.observeAll].
 * UNREVIEWED rows form the active review queue; APPROVED rows are exposed
 * separately so the caregiver can promote them into the people gallery.
 * Approve persists the new [CaregiverStatus] through the repository; reject
 * deletes the person's face snapshot and the row itself. In both cases the row
 * leaves the queue automatically when the Room Flow re-emits. No other
 * repository or engine is touched, and raw exceptions never reach the UI.
 */
@HiltViewModel
class UnknownPeopleReviewViewModel @Inject constructor(
    private val unknownPersonRepository: UnknownPersonRepository,
    private val fileStorageManager: FileStorageManager
) : ViewModel() {

    private val _uiState = MutableStateFlow<UnknownPeopleReviewUiState>(
        UnknownPeopleReviewUiState.Loading
    )
    val uiState: StateFlow<UnknownPeopleReviewUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                unknownPersonRepository.observeAll().collect { entities ->
                    val queue = UnknownPeopleReviewMapper.unreviewedQueue(entities)
                    val approved = UnknownPeopleReviewMapper.approvedQueue(entities)
                    _uiState.value = if (queue.isEmpty() && approved.isEmpty()) {
                        UnknownPeopleReviewUiState.Empty
                    } else {
                        UnknownPeopleReviewUiState.Ready(
                            people = queue.map(UnknownPeopleReviewMapper::toItem),
                            approved = approved.map(UnknownPeopleReviewMapper::toItem)
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = UnknownPeopleReviewUiState.Error(UNABLE_TO_LOAD_MESSAGE)
            }
        }
    }

    /** Approves [unknownPersonId], persisting the caregiver label/relationship. */
    fun approve(unknownPersonId: String, label: String?, relationship: String?) {
        viewModelScope.launch {
            try {
                val entity = unknownPersonRepository.getById(unknownPersonId)
                    ?: return@launch
                if (entity.caregiverStatus != CaregiverStatus.UNREVIEWED) return@launch
                unknownPersonRepository.update(
                    entity.copy(
                        caregiverStatus = CaregiverStatus.APPROVED,
                        caregiverLabel = label?.takeIf { it.isNotBlank() },
                        caregiverRelationship = relationship?.takeIf { it.isNotBlank() }
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = UnknownPeopleReviewUiState.Error(UNABLE_TO_APPROVE_MESSAGE)
            }
        }
    }

    /**
     * Rejects [unknownPersonId]: deletes the person's face snapshot and the
     * corresponding unknown-person row. A rejected row is invisible to every
     * screen, so retaining it (and its face image) indefinitely is dead data
     * with no consumer — removing both keeps the database and on-disk files
     * consistent. File deletion is best-effort: a failure does not block the
     * row removal or crash the flow.
     */
    fun reject(unknownPersonId: String) {
        viewModelScope.launch {
            try {
                val entity = unknownPersonRepository.getById(unknownPersonId)
                    ?: return@launch
                if (entity.caregiverStatus != CaregiverStatus.UNREVIEWED) return@launch
                fileStorageManager.delete(File(entity.snapshotPath))
                unknownPersonRepository.delete(entity)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = UnknownPeopleReviewUiState.Error(UNABLE_TO_REJECT_MESSAGE)
            }
        }
    }

    private companion object {
        const val UNABLE_TO_LOAD_MESSAGE = "Unable to load unknown people."
        const val UNABLE_TO_APPROVE_MESSAGE = "Unable to approve this person."
        const val UNABLE_TO_REJECT_MESSAGE = "Unable to reject this person."
    }
}
