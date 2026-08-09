package com.smritilens.re_lens.core.memory.question

/**
 * Typed failure raised by [RepeatedQuestionDetector.detect] for invalid input
 * or configuration.
 *
 * Expected validation failures are represented by sealed subtypes instead of a
 * generic exception, so callers can handle them without string matching.
 */
sealed class RepeatedQuestionException(message: String) : Exception(message) {

    /** Input normalizes to an empty token set; there is nothing to compare. */
    class EmptyQuery(
        val queryText: String
    ) : RepeatedQuestionException(
        "Empty query: the question normalizes to no meaningful tokens."
    )

    /** `repeatWindowMillis` must be `> 0`. */
    class InvalidWindow(
        val windowMillis: Long
    ) : RepeatedQuestionException(
        "Invalid repeat window: expected repeatWindowMillis > 0, but was $windowMillis."
    )

    /** `similarityThreshold` must be within `0.0..1.0`. */
    class InvalidThreshold(
        val threshold: Double
    ) : RepeatedQuestionException(
        "Invalid threshold: expected similarityThreshold in 0.0..1.0, but was $threshold."
    )
}