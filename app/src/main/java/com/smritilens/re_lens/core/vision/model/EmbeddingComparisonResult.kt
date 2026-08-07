package com.smritilens.re_lens.core.vision.model

/**
 * Immutable outcome of comparing two [FaceEmbedding] vectors.
 *
 * @property similarityScore Cosine similarity in `[-1, 1]`; `1.0` means the
 *   vectors point in the same direction, `-1.0` in opposite directions, `0.0`
 *   that they are orthogonal.
 * @property distance Cosine distance `1.0 - similarityScore`, so `0.0` is an
 *   identical direction and `2.0` the maximum distance.
 * @property matched Whether [similarityScore] meets the
 *   [comparison threshold][thresholdUsed] (`similarity >= threshold`).
 * @property thresholdUsed The threshold [matched] was evaluated against.
 */
data class EmbeddingComparisonResult(
    val similarityScore: Float,
    val distance: Float,
    val matched: Boolean,
    val thresholdUsed: Float
)
