package com.smritilens.re_lens.core.ai.impl

import com.smritilens.re_lens.core.model.CaptureAngle
import kotlin.math.sqrt

/**
 * Pure, dependency-free face matching math extracted from
 * [FaceRecognitionEngineImpl] so it can be unit-tested in isolation.
 *
 * It owns three responsibilities:
 *  - [isUsable]: a vector counts only when finite and non-zero in norm.
 *  - [cosineSimilarity]: single-pass cosine of two equal-length vectors,
 *    returning `null` for any unusable input so corrupt gallery rows are
 *    skipped rather than breaking a recognition pass.
 *  - [bestMatch]: the best-scoring candidate across a whole gallery in one
 *    pass with no intermediate allocations (O(n), constant memory).
 *
 * ANN determination: with ~a few people each enrolled across 5 angles and a
 * fixed 512-dimensional embedding, a full brute-force scan is a handful of
 * fused multiply-adds that completes in the single-digit microseconds range.
 * An approximate nearest-neighbour index would add build-time import, a second
 * dependency and tuning burden for zero measurable latency win at this scale,
 * so brute force is deliberately kept. See `docs/face_matching_strategy.md`.
 */
class EmbeddingMatcher(private val matchThreshold: Float) {

    /** A stored gallery row reduced to the fields matching needs. */
    data class Candidate(
        val personId: String,
        val captureAngle: CaptureAngle?,
        val embedding: FloatArray
    )

    /** The winning gallery row plus its similarity score. */
    data class MatchResult(
        val personId: String,
        val captureAngle: CaptureAngle?,
        val cosine: Float
    )

    /** A query vector is usable only when finite and non-zero in norm. */
    fun isUsable(embedding: FloatArray): Boolean {
        if (embedding.isEmpty()) return false
        var normSq = 0.0
        for (value in embedding) {
            if (!value.isFinite()) return false
            normSq += value * value
        }
        return normSq > 0.0
    }

    /**
     * Cosine similarity between two equal-length vectors, in a single pass
     * with no intermediate allocations. Returns `null` when either vector is
     * unusable (wrong length, non-finite value, or zero norm).
     */
    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float? {
        if (a.size != b.size) return null
        var dot = 0.0
        var normA = 0.0
        var normB = 0.0
        for (i in a.indices) {
            val av = a[i]
            val bv = b[i]
            if (!av.isFinite() || !bv.isFinite()) return null
            dot += av * bv
            normA += av * av
            normB += bv * bv
        }
        if (normA <= 0.0 || normB <= 0.0) return null
        return (dot / sqrt(normA * normB)).toFloat()
    }

    /**
     * Scans a gallery once, keeping the highest-scoring usable candidate.
     * Returns `null` when the gallery is empty or no candidate produced a
     * usable score; corrupt rows are skipped per-row.
     */
    fun bestMatch(query: FloatArray, candidates: Sequence<Candidate>): MatchResult? {
        var bestCosine = -1f
        var best: Candidate? = null
        for (candidate in candidates) {
            val cosine = cosineSimilarity(query, candidate.embedding) ?: continue
            if (cosine > bestCosine) {
                bestCosine = cosine
                best = candidate
            }
        }
        return best?.let { MatchResult(it.personId, it.captureAngle, bestCosine) }
    }

    /** The recognition decision: at or above the configured threshold. */
    fun isAboveThreshold(result: MatchResult): Boolean =
        result.cosine >= matchThreshold
}
