package com.smritilens.re_lens.core.memory

/**
 * Typed failure from the keyword extraction pipeline.
 *
 * @property reason the failure category (see [Reason]).
 */
class KeywordExtractionException(
    val reason: Reason,
    message: String? = null
) : Exception(message) {

    enum class Reason {
        /** The summary contains no text to extract from. */
        INVALID_INPUT
    }
}
