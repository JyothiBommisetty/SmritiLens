package com.smritilens.re_lens.feature.unknownPeople

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.domain.repository.FaceCaptureRepository
import com.smritilens.re_lens.domain.repository.FaceEmbeddingRepository
import com.smritilens.re_lens.domain.repository.PersonRepository
import com.smritilens.re_lens.domain.repository.UnknownPersonRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Outcome of a promotion attempt, deliberately kept display-safe and plain. */
internal sealed interface PromotionOutcome {
    data object Promoted : PromotionOutcome
    data object DuplicateName : PromotionOutcome
    data object NotFound : PromotionOutcome
    data object NotEligible : PromotionOutcome
}

/**
 * Pure, JVM-testable orchestration for promoting one approved unknown person
 * into the people gallery. Uses only the injected repository contracts; the
 * DAO/Room database never reaches this class or the ViewModel.
 *
 * Ordering is intentional: the case-insensitive duplicate check runs before any
 * write, and the unknown row is deleted only after all three target rows have
 * persisted. The repository layer exposes no transaction boundary, so the
 * insert sequence is not atomic: if a later insert fails after an earlier one
 * succeeded, the earlier rows remain. A retry then stops at the duplicate guard
 * and leaves the unknown row in place instead of creating a second person.
 */
internal class UnknownPersonPromoter(
    private val personRepository: PersonRepository,
    private val faceEmbeddingRepository: FaceEmbeddingRepository,
    private val faceCaptureRepository: FaceCaptureRepository,
    private val unknownPersonRepository: UnknownPersonRepository
) {

    suspend fun promote(unknownId: String): PromotionOutcome {
        val entity = unknownPersonRepository.getById(unknownId)
            ?: return PromotionOutcome.NotFound
        if (!UnknownPersonPromotionMapper.isEligible(entity)) return PromotionOutcome.NotEligible

        val name = UnknownPersonPromotionMapper.targetName(entity)
        if (personRepository.getPersonByName(name) != null) return PromotionOutcome.DuplicateName

        val now = LocalDateTime.now()
        val personId = UUID.randomUUID().toString()
        personRepository.insert(UnknownPersonPromotionMapper.personEntity(entity, personId, now))
        faceEmbeddingRepository.insert(
            UnknownPersonPromotionMapper.faceEmbeddingEntity(
                entity,
                personId,
                UUID.randomUUID().toString(),
                now
            )
        )
        faceCaptureRepository.insert(
            UnknownPersonPromotionMapper.faceCaptureEntity(
                entity,
                personId,
                UUID.randomUUID().toString(),
                now
            )
        )
        unknownPersonRepository.delete(entity)
        return PromotionOutcome.Promoted
    }
}

/**
 * Thin [ViewModel] around [UnknownPersonPromoter]. Exposes only a transient,
 * safe message channel and an in-flight flag; the embedding and all raw
 * persistence details stay behind the repository boundary and never reach the
 * UI.
 */
@HiltViewModel
class UnknownPeoplePromotionViewModel @Inject constructor(
    personRepository: PersonRepository,
    faceEmbeddingRepository: FaceEmbeddingRepository,
    faceCaptureRepository: FaceCaptureRepository,
    unknownPersonRepository: UnknownPersonRepository
) : ViewModel() {

    private val promoter = UnknownPersonPromoter(
        personRepository = personRepository,
        faceEmbeddingRepository = faceEmbeddingRepository,
        faceCaptureRepository = faceCaptureRepository,
        unknownPersonRepository = unknownPersonRepository
    )

    private val _promotionMessage = MutableStateFlow<String?>(null)
    val promotionMessage: StateFlow<String?> = _promotionMessage.asStateFlow()

    private val _isPromoting = MutableStateFlow(false)
    val isPromoting: StateFlow<Boolean> = _isPromoting.asStateFlow()

    /**
     * Promotes the unknown row with id [unknownPersonId]. On success the row
     * disappears from the Approved list when the Room Flow re-emits.
     */
    fun promote(unknownPersonId: String) {
        if (_isPromoting.value) return
        _isPromoting.value = true
        viewModelScope.launch {
            try {
                when (promoter.promote(unknownPersonId)) {
                    PromotionOutcome.Promoted -> Unit
                    PromotionOutcome.DuplicateName ->
                        _promotionMessage.value = DUPLICATE_NAME_MESSAGE
                    PromotionOutcome.NotFound, PromotionOutcome.NotEligible -> Unit
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _promotionMessage.value = UNABLE_TO_SAVE_MESSAGE
            } finally {
                _isPromoting.value = false
            }
        }
    }

    fun clearPromotionMessage() {
        _promotionMessage.value = null
    }

    private companion object {
        const val DUPLICATE_NAME_MESSAGE = "A person with this name already exists."
        const val UNABLE_TO_SAVE_MESSAGE = "Unable to save this person."
    }
}
