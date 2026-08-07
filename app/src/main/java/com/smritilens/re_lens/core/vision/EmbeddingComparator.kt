package com.smritilens.re_lens.core.vision

import com.smritilens.re_lens.core.vision.model.EmbeddingComparisonResult
import com.smritilens.re_lens.core.vision.model.FaceEmbedding

/**
 * Compares two face embeddings.
 *
 * This is the pure matching boundary: it compares exactly two [FaceEmbedding]
 * vectors and returns an immutable [EmbeddingComparisonResult]. It knows
 * nothing about identities, people, repositories, Room, recognition, or
 * persistence — it never looks anything up and never returns a `Person`.
 *
 * Contract:
 * - Accepts only already-produced [FaceEmbedding] vectors (Task 2.4 output).
 * - Validates vector compatibility (same size, non-empty, all values finite,
 *   non-zero magnitude) and the threshold before comparing.
 * - Runs a single pass over the vectors, computing the cosine similarity
 *   without allocating intermediate arrays.
 * - Throws a typed [EmbeddingComparisonException] on invalid input rather than
 *   fabricating a score.
 */
interface EmbeddingComparator {

    /**
     * Compares [first] and [second] and returns the similarity outcome.
     *
     * @param threshold Similarity at/above which [EmbeddingComparisonResult.matched]
     *   is `true`. Must be finite and within `[-1, 1]`.
     * @throws EmbeddingComparisonException with a typed
     *   [EmbeddingComparisonException.Type] when the vectors are incompatible,
     *   non-finite, zero-magnitude, or the threshold is invalid.
     */
    fun compare(
        first: FaceEmbedding,
        second: FaceEmbedding,
        threshold: Float = DEFAULT_MATCH_THRESHOLD
    ): EmbeddingComparisonResult

    companion object {
        /**
         * Conventional FaceNet match threshold: embeddings with cosine
         * similarity at/above this value are considered the same identity.
         */
        const val DEFAULT_MATCH_THRESHOLD = 0.75f
    }
}
