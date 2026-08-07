package com.smritilens.re_lens.core.vision

import com.smritilens.re_lens.core.vision.model.AlignedFaceImage
import com.smritilens.re_lens.core.vision.model.FaceEmbedding
import com.smritilens.re_lens.core.vision.model.RecognitionCandidate
import com.smritilens.re_lens.core.vision.model.RecognitionResult
import com.smritilens.re_lens.core.vision.model.RecognitionResultKind
import com.smritilens.re_lens.data.local.entity.FaceEmbeddingEntity
import com.smritilens.re_lens.domain.repository.FaceEmbeddingRepository
import com.smritilens.re_lens.domain.repository.PersonRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Production [RecognitionEngine] built on the Task 2.4 [FaceEmbeddingEngine],
 * the Task 2.5 [EmbeddingComparator], and the domain repositories.
 *
 * Pipeline (per call):
 * 1. Embed the [AlignedFaceImage] via [FaceEmbeddingEngine] (off the main
 *    thread).
 * 2. Load every registered embedding via `FaceEmbeddingRepository.getAll()`.
 * 3. Compare the query against every embedding with [EmbeddingComparator] —
 *    a **single pass** over the gallery, keeping a fixed-size top-5 candidate
 *    table keyed by person (each person's best embedding).
 * 4. Rank candidates by descending similarity and apply the threshold.
 * 5. Return [RecognitionResultKind.KNOWN] with the best match, or
 *    [RecognitionResultKind.UNKNOWN] with the ranked candidates.
 *
 * Robustness:
 * - Corrupt stored embeddings (wrong size, NaN/Inf, zero magnitude, empty) are
 *   skipped per-row instead of failing the whole recognition; the comparator's
 *   typed [EmbeddingComparisonException] is what makes this safe.
 * - Embedding failures surface as a typed [RecognitionResultKind.ERROR] result
 *   with a [RecognitionException] cause — never a fabricated score.
 * - No unknown-person persistence, no Room writes, no repository mutation.
 *
 * Performance:
 * - The query [FaceEmbedding] is reused for every comparison (the comparator
 *   never mutates inputs); only one tiny stored wrapper is allocated per row.
 * - The candidate table is a fixed 5-slot array — O(5) updates per row, no
 *   per-row hash allocation — so the whole scan is a single allocation-light
 *   pass. Gallery/norm caching is left for a later optimization milestone.
 */
@Singleton
class RecognitionEngineImpl @Inject constructor(
    private val faceEmbeddingEngine: FaceEmbeddingEngine,
    private val embeddingComparator: EmbeddingComparator,
    private val personRepository: PersonRepository,
    private val faceEmbeddingRepository: FaceEmbeddingRepository
) : RecognitionEngine {

    override suspend fun recognize(
        alignedFace: AlignedFaceImage,
        threshold: Float
    ): RecognitionResult = withContext(Dispatchers.Default) {
        val startedAtNanos = System.nanoTime()
        val query = try {
            faceEmbeddingEngine.embed(alignedFace).embedding
        } catch (e: FaceEmbeddingException) {
            return@withContext errorResult(
                startedAtNanos = startedAtNanos,
                threshold = threshold,
                cause = RecognitionException(
                    RecognitionException.Type.EMBEDDING_FAILED,
                    "Face embedding generation failed.",
                    e
                )
            )
        }
        match(query, threshold, startedAtNanos)
    }

    /**
     * Internal seam for pure-JVM unit tests: runs the gallery scan and
     * threshold decision from an already-produced query embedding. The public
     * entry point is [recognize].
     */
    internal suspend fun match(
        query: FaceEmbedding,
        threshold: Float,
        startedAtNanos: Long = System.nanoTime()
    ): RecognitionResult {
        if (!query.isUsable()) {
            return errorResult(
                startedAtNanos = startedAtNanos,
                threshold = threshold,
                cause = RecognitionException(
                    RecognitionException.Type.UNUSABLE_QUERY,
                    "The query embedding is empty, non-finite, or zero-magnitude."
                )
            )
        }

        val gallery = try {
            faceEmbeddingRepository.getAll()
        } catch (e: Exception) {
            return errorResult(
                startedAtNanos = startedAtNanos,
                threshold = threshold,
                cause = RecognitionException(
                    RecognitionException.Type.GALLERY_LOAD_FAILED,
                    "Failed to load registered embeddings.",
                    e
                )
            )
        }

        val names = try {
            personRepository.observePeople().first().associate { it.personId to it.name }
        } catch (e: Exception) {
            return errorResult(
                startedAtNanos = startedAtNanos,
                threshold = threshold,
                cause = RecognitionException(
                    RecognitionException.Type.PEOPLE_LOAD_FAILED,
                    "Failed to load people for candidate names.",
                    e
                )
            )
        }

        val table = CandidateTable(TOP_CANDIDATE_COUNT)
        for (entity in gallery) {
            val score = scoreAgainst(query, entity) ?: continue // corrupt row, skip
            table.consider(entity.personId, score)
        }

        val candidates = table.toCandidates(names)
        val rawBest = table.best
        val matched = rawBest
            ?.takeIf { it.score >= threshold }
            ?.let { best -> candidates.firstOrNull { it.personId == best.personId } }

        return RecognitionResult(
            kind = if (matched != null) {
                RecognitionResultKind.KNOWN
            } else {
                RecognitionResultKind.UNKNOWN
            },
            bestMatch = matched,
            candidates = candidates,
            inferenceTimeMillis = (System.nanoTime() - startedAtNanos) / NANOS_PER_MILLI,
            thresholdUsed = threshold
        )
    }

    /**
     * Scores a stored embedding against the (reused) query embedding. Returns
     * `null` for a corrupt row so recognition continues past it.
     */
    private fun scoreAgainst(query: FaceEmbedding, entity: FaceEmbeddingEntity): Float? =
        try {
            embeddingComparator.compare(
                first = query,
                second = FaceEmbedding(
                    embedding = entity.embedding,
                    vectorSize = entity.embedding.size,
                    inferenceTimeMillis = 0L,
                    modelVersion = FaceModelLoader.MODEL_VERSION
                )
            ).similarityScore
        } catch (e: EmbeddingComparisonException) {
            null
        }

    private fun errorResult(
        startedAtNanos: Long,
        threshold: Float,
        cause: RecognitionException
    ): RecognitionResult = RecognitionResult(
        kind = RecognitionResultKind.ERROR,
        bestMatch = null,
        candidates = emptyList(),
        inferenceTimeMillis = (System.nanoTime() - startedAtNanos) / NANOS_PER_MILLI,
        thresholdUsed = threshold,
        cause = cause
    )

    private fun FaceEmbedding.isUsable(): Boolean {
        if (embedding.isEmpty() || embedding.size != vectorSize) return false
        var normSquared = 0.0
        for (value in embedding) {
            if (!value.isFinite()) return false
            normSquared += value * value
        }
        return normSquared > 0.0
    }

    companion object {
        /** How many ranked candidates the result exposes (top 5). */
        const val TOP_CANDIDATE_COUNT = 5

        private const val NANOS_PER_MILLI = 1_000_000L
    }
}

/**
 * Fixed-size descending-ranked table of at most [capacity] person candidates,
 * keyed by person id so a person can appear once with their best score.
 *
 * Allocation-light: two fixed arrays sized to [capacity], updated in place with
 * a linear scan (O(capacity)) — no hashing, no per-row allocation. Insertion
 * order is not preserved; ties keep the incumbent.
 */
private class CandidateTable(private val capacity: Int) {

    private val personIds = arrayOfNulls<String>(capacity)
    private val scores = FloatArray(capacity)
    private var size = 0

    /** Highest-scoring entry, or `null` when nothing was considered. */
    val best: Candidate?
        get() = if (size > 0) Candidate(personIds[0]!!, scores[0]) else null

    /**
     * Registers [personId] with [score], keeping only each person's best score
     * and the overall top [capacity] people.
     */
    fun consider(personId: String, score: Float) {
        val existing = indexOf(personId)
        if (existing >= 0) {
            if (score > scores[existing]) {
                scores[existing] = score
                siftUp(existing)
            }
            return
        }
        if (size < capacity) {
            personIds[size] = personId
            scores[size] = score
            size++
            siftUp(size - 1)
        } else if (score > scores[size - 1]) {
            personIds[size - 1] = personId
            scores[size - 1] = score
            siftUp(size - 1)
        }
    }

    /** Resolves the ranked table to candidates, skipping orphaned person ids. */
    fun toCandidates(names: Map<String, String>): List<RecognitionCandidate> {
        val result = ArrayList<RecognitionCandidate>(size)
        for (i in 0 until size) {
            val personId = personIds[i] ?: continue
            val personName = names[personId] ?: continue
            result.add(RecognitionCandidate(personId, personName, scores[i]))
        }
        return result
    }

    private fun indexOf(personId: String): Int {
        for (i in 0 until size) {
            if (personIds[i] == personId) return i
        }
        return -1
    }

    private fun siftUp(index: Int) {
        var i = index
        while (i > 0 && scores[i] > scores[i - 1]) {
            swap(i, i - 1)
            i--
        }
    }

    private fun swap(i: Int, j: Int) {
        val personId = personIds[i]
        personIds[i] = personIds[j]
        personIds[j] = personId
        val score = scores[i]
        scores[i] = scores[j]
        scores[j] = score
    }
}

/** A raw (unresolved) best entry before name lookup. */
private data class Candidate(
    val personId: String,
    val score: Float
)
