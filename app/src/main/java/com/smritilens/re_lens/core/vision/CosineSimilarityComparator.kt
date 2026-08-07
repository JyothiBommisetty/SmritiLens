package com.smritilens.re_lens.core.vision

import com.smritilens.re_lens.core.vision.model.EmbeddingComparisonResult
import com.smritilens.re_lens.core.vision.model.FaceEmbedding
import javax.inject.Inject
import kotlin.math.sqrt

/**
 * Cosine-similarity implementation of [EmbeddingComparator].
 *
 * The cosine similarity of two vectors is the cosine of the angle between
 * them, `(a·b) / (||a|| · ||b||)`, which is equivalent to normalizing both
 * vectors and taking the dot product — so "normalize if required" is handled
 * mathematically without allocating normalized copies of the caller-owned
 * input arrays.
 *
 * Performance:
 * - **Single pass:** one loop accumulates the dot product and both squared
 *   norms together (three accumulations per element).
 * - **No allocations:** only loop-local primitives are used; the sole object
 *   created is the returned [EmbeddingComparisonResult].
 * - Accumulation runs in `Double` to keep rounding error negligible over 512
 *   dimensions; the final score is narrowed to `Float`.
 *
 * The vectors are never mutated; the caller retains ownership of their
 * [FaceEmbedding]s.
 */
class CosineSimilarityComparator @Inject constructor() : EmbeddingComparator {

    override fun compare(
        first: FaceEmbedding,
        second: FaceEmbedding,
        threshold: Float
    ): EmbeddingComparisonResult {
        val a = validate(first, "first")
        val b = validate(second, "second")
        if (a.size != b.size || first.vectorSize != a.size || second.vectorSize != b.size) {
            throw EmbeddingComparisonException(
                EmbeddingComparisonException.Type.MISMATCHED_VECTOR_SIZE,
                "Vectors have different sizes: ${a.size} vs ${b.size}."
            )
        }
        validateThreshold(threshold)

        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            val av = a[i].toDouble()
            val bv = b[i].toDouble()
            dot += av * bv
            normA += av * av
            normB += bv * bv
        }
        if (normA == 0.0 || normB == 0.0) {
            throw EmbeddingComparisonException(
                EmbeddingComparisonException.Type.ZERO_MAGNITUDE,
                "A vector has zero magnitude; cosine similarity is undefined."
            )
        }

        val similarity = (dot / (sqrt(normA) * sqrt(normB))).toFloat()
        return EmbeddingComparisonResult(
            similarityScore = similarity,
            distance = 1.0f - similarity,
            matched = similarity >= threshold,
            thresholdUsed = threshold
        )
    }

    private fun validate(embedding: FaceEmbedding, name: String): FloatArray {
        val vector = embedding.embedding
        if (vector.isEmpty()) {
            throw EmbeddingComparisonException(
                EmbeddingComparisonException.Type.EMPTY_VECTOR,
                "The $name embedding is empty."
            )
        }
        for (value in vector) {
            if (!value.isFinite()) {
                throw EmbeddingComparisonException(
                    EmbeddingComparisonException.Type.NON_FINITE_VALUES,
                    "The $name embedding contains a non-finite value ($value)."
                )
            }
        }
        return vector
    }

    private fun validateThreshold(threshold: Float) {
        if (!threshold.isFinite() || threshold < -1.0f || threshold > 1.0f) {
            throw EmbeddingComparisonException(
                EmbeddingComparisonException.Type.INVALID_THRESHOLD,
                "Threshold must be finite and within [-1, 1], got $threshold."
            )
        }
    }
}
