package com.smritilens.re_lens.core.memory.question

/**
 * Deterministic, reusable detection of whether a newly submitted question is
 * the same or sufficiently similar to a recent question within a configurable
 * time window.
 *
 * Implementations query exclusively through
 * [com.smritilens.re_lens.domain.repository.QuestionLogRepository] (never the
 * DAO), compare normalized token sets with Jaccard similarity, and never modify
 * the persisted question log. Recording the *new* question (including
 * incrementing `repeatCount`) is the caller's responsibility through the same
 * repository contract.
 *
 * The engine is read-only and side-effect free with respect to storage.
 */
interface RepeatedQuestionDetector {

    /**
     * Detects whether [queryText] repeats a question logged within
     * [repeatWindowMillis] before [currentTime].
     *
     * Comparison is case-insensitive, whitespace/stop-word normalized, and
     * punctuation-agnostic (see `docs/repeated_question_detection.md`). The
     * highest-similarity eligible log wins; ties break newest-first then by
     * ascending `questionId`.
     *
     * @throws RepeatedQuestionException.EmptyQuery when [queryText] normalizes
     *   to an empty token set.
     * @throws RepeatedQuestionException.InvalidWindow when [repeatWindowMillis]
     *   is not positive.
     * @throws RepeatedQuestionException.InvalidThreshold when
     *   [similarityThreshold] is outside `0.0..1.0`.
     */
    suspend fun detect(
        queryText: String,
        currentTime: java.time.LocalDateTime,
        repeatWindowMillis: Long = DEFAULT_REPEAT_WINDOW_MILLIS,
        similarityThreshold: Double = DEFAULT_SIMILARITY_THRESHOLD
    ): RepeatedQuestionResult

    companion object {
        /** Default repeat window: ten minutes, in milliseconds. */
        const val DEFAULT_REPEAT_WINDOW_MILLIS: Long = 10 * 60 * 1000L

        /**
         * Default similarity threshold (Jaccard). Chosen so that near-identical
         * phrasings (which normalize to identical token sets, Jaccard = 1.0) are
         * always detected, while unrelated questions remain far below it. Any
         * overlap of the normalized tokens above this value is treated as a
         * repeat. See `docs/repeated_question_detection.md`.
         */
        const val DEFAULT_SIMILARITY_THRESHOLD: Double = 0.5
    }
}