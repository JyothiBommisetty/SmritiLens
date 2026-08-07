package com.smritilens.re_lens.core.vision.model

/**
 * A person (and their best similarity score) among the top recognition
 * candidates.
 *
 * @property personId The person's id.
 * @property personName The person's display name.
 * @property similarityScore Cosine similarity of this person's best matching
 *   registered embedding against the query embedding.
 */
data class RecognitionCandidate(
    val personId: String,
    val personName: String,
    val similarityScore: Float
)
