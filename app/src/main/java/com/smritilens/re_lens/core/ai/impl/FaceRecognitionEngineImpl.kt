package com.smritilens.re_lens.core.ai.impl

import com.smritilens.re_lens.core.ai.contracts.FaceEmbeddingEngine
import com.smritilens.re_lens.core.ai.contracts.FaceRecognitionEngine
import com.smritilens.re_lens.core.ai.exceptions.RecognitionError
import com.smritilens.re_lens.core.ai.models.RecognitionResult
import com.smritilens.re_lens.core.ai.models.RecognizedPerson
import com.smritilens.re_lens.core.ai.models.UnknownPerson
import com.smritilens.re_lens.core.common.OperationResult
import com.smritilens.re_lens.core.model.CaregiverStatus
import com.smritilens.re_lens.data.local.entity.PersonEntity
import com.smritilens.re_lens.data.local.entity.UnknownPersonEntity
import com.smritilens.re_lens.domain.repository.FaceEmbeddingRepository
import com.smritilens.re_lens.domain.repository.PersonRepository
import com.smritilens.re_lens.domain.repository.UnknownPersonRepository
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Production face recognition built on the enrolled FaceNet embeddings.
 *
 * Pipeline: query snapshot → [FaceEmbeddingEngine] (real inference, off main
 * thread) → cosine similarity against *every* stored embedding → highest
 * score wins → threshold decision. A match at or above the configured
 * threshold yields a [RecognizedPerson]; anything below (or an empty/corrupt
 * gallery) yields a persisted [UnknownPersonEntity] and an [UnknownPerson].
 *
 * Robustness:
 *  - Corrupted stored embeddings (wrong length, NaN/Inf, zero norm) are
 *    skipped per-row instead of failing the whole recognition.
 *  - A missing/corrupt model surfaces as a typed
 *    `ModelNotAvailableError` cause and never fabricates a result.
 *  - Nothing is logged; embeddings are never printed.
 */
@Singleton
class FaceRecognitionEngineImpl @Inject constructor(
    private val faceEmbeddingEngine: FaceEmbeddingEngine,
    private val faceEmbeddingRepository: FaceEmbeddingRepository,
    private val personRepository: PersonRepository,
    private val unknownPersonRepository: UnknownPersonRepository,
    @param:Named(MATCH_THRESHOLD_QUALIFIER) private val matchThreshold: Float
) : FaceRecognitionEngine {

    override suspend fun generateEmbedding(snapshotPath: String): OperationResult<FloatArray> =
        when (val result = faceEmbeddingEngine.generateEmbedding(snapshotPath)) {
            is OperationResult.Success -> OperationResult.Success(result.data.embedding)
            is OperationResult.Error -> OperationResult.Error(result.message, result.cause)
            OperationResult.Loading -> OperationResult.Loading
        }

    override suspend fun recognize(snapshotPath: String): OperationResult<RecognitionResult> =
        withContext(Dispatchers.Default) {
            when (val queryResult = faceEmbeddingEngine.generateEmbedding(snapshotPath)) {
                is OperationResult.Error ->
                    OperationResult.Error(queryResult.message, queryResult.cause)
                OperationResult.Loading -> OperationResult.Loading
                is OperationResult.Success -> {
                    val query = queryResult.data.embedding
                    if (!matcher.isUsable(query)) {
                        OperationResult.Error(
                            message = "Could not produce a usable query embedding.",
                            cause = RecognitionError("Unusable embedding generated from: $snapshotPath")
                        )
                    } else {
                        matchAndDecide(snapshotPath, query)
                    }
                }
            }
        }

    /**
     * Scans the whole gallery once via [EmbeddingMatcher.bestMatch], keeps the
     * best scoring row (and its person + angle), then applies the threshold.
     * O(n) with a single pass and no per-row allocations.
     */
    private suspend fun matchAndDecide(
        snapshotPath: String,
        query: FloatArray
    ): OperationResult<RecognitionResult> {
        val stored = faceEmbeddingRepository.getAll()

        val match = matcher.bestMatch(
            query = query,
            candidates = stored.asSequence().map {
                EmbeddingMatcher.Candidate(
                    personId = it.personId,
                    captureAngle = it.captureAngle,
                    embedding = it.embedding
                )
            }
        )

        val matchesThreshold = match != null && matcher.isAboveThreshold(match)
        if (!matchesThreshold) {
            val unknown = persistUnknown(snapshotPath, query, match?.cosine ?: -1f)
            return OperationResult.Success(
                RecognitionResult(
                    snapshotPath = snapshotPath,
                    recognizedPeople = emptyList(),
                    unknownPeople = listOf(unknown)
                )
            )
        }

        val people = personRepository.observePeople().first()
        val person = people.firstOrNull { it.personId == match.personId }
            ?: // Enrolled embedding with no person row (data inconsistency) —
                // never crash; fall back to unknown so the caller sees a result.
                return OperationResult.Success(
                    RecognitionResult(
                        snapshotPath = snapshotPath,
                        recognizedPeople = emptyList(),
                        unknownPeople = listOf(persistUnknown(snapshotPath, query, match.cosine))
                    )
                )

        updateHighestConfidenceIfNeeded(person, match.cosine)

        return OperationResult.Success(
            RecognitionResult(
                snapshotPath = snapshotPath,
                recognizedPeople = listOf(
                    RecognizedPerson(
                        personId = person.personId,
                        name = person.name,
                        relationship = person.relationship,
                        confidenceScore = match.cosine,
                        captureAngle = match.captureAngle
                    )
                ),
                unknownPeople = emptyList()
            )
        )
    }

    /** Persists an [UnknownPersonEntity] and returns its domain model. */
    private suspend fun persistUnknown(
        snapshotPath: String,
        query: FloatArray,
        confidence: Float
    ): UnknownPerson {
        val unknownPersonId = UUID.randomUUID().toString()
        unknownPersonRepository.insert(
            UnknownPersonEntity(
                unknownPersonId = unknownPersonId,
                snapshotPath = snapshotPath,
                faceEmbedding = query,
                conversationSummary = null,
                contextKeywords = emptyList(),
                confidenceScore = confidence,
                createdAt = LocalDateTime.now(),
                caregiverStatus = CaregiverStatus.UNREVIEWED,
                caregiverLabel = null,
                caregiverRelationship = null
            )
        )
        return UnknownPerson(
            unknownPersonId = unknownPersonId,
            snapshotPath = snapshotPath,
            faceEmbedding = query,
            confidenceScore = confidence,
            contextKeywords = emptyList()
        )
    }

    /**
     * Updates [PersonEntity.highestConfidenceScore] when the new match is
     * stronger than the previously recorded best. Best-effort: a failure to
     * persist the score never prevents the recognition result from being
     * returned.
     */
    private suspend fun updateHighestConfidenceIfNeeded(
        person: PersonEntity,
        confidence: Float
    ) {
        val current = person.highestConfidenceScore
        if (current == null || confidence > current) {
            try {
                personRepository.update(
                    person.copy(
                        highestConfidenceScore = confidence,
                        updatedAt = LocalDateTime.now()
                    )
                )
            } catch (_: Exception) {
                // Non-fatal: score update failure never prevents recognition.
            }
        }
    }

    private val matcher = EmbeddingMatcher(matchThreshold)

    companion object {
        /** Dagger qualifier for the injectable [FaceRecognitionConfig.DEFAULT_MATCH_THRESHOLD]. */
        const val MATCH_THRESHOLD_QUALIFIER = "faceMatchThreshold"
    }
}
