package com.smritilens.re_lens.core.memory.builder

/**
 * Typed failure from the memory builder pipeline.
 *
 * @property reason the failure category (see [Reason]).
 */
class MemoryBuildException(
    val reason: Reason,
    message: String? = null
) : Exception(message) {

    enum class Reason {
        /** The summary's `summary` field is blank. */
        EMPTY_SUMMARY,

        /** The summary's `title` field is blank. */
        MISSING_TITLE,

        /** The supplied importance score is outside `0f..1f`. */
        INVALID_IMPORTANCE_SCORE,

        /** A person id was supplied but is blank. */
        INVALID_PERSON_ID,

        /** The supplied source type is not [com.smritilens.re_lens.core.model.SourceType.CONVERSATION]. */
        UNSUPPORTED_SOURCE
    }
}
