package com.smritilens.re_lens.core.ai.impl

/**
 * Single source of truth for face recognition tuning. Values live here instead
 * of being scattered through the matching code so they can be adjusted (or
 * injected) without touching the algorithm.
 */
object FaceRecognitionConfig {

    /**
     * Minimum cosine similarity for a match to count as a recognized person.
     * Cosine similarity ranges from -1..1 where 1 is an identical direction;
     * FaceNet embeddings of the same identity typically sit well above 0.75
     * while different identities sit below it.
     */
    const val DEFAULT_MATCH_THRESHOLD = 0.75f
}
