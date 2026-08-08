package com.smritilens.re_lens.core.conversation

/**
 * Typed failure from a [ConversationBuilder].
 *
 * @property type the failure category (see [Type]).
 */
class ConversationArtifactException(
    val type: Type,
    message: String? = null,
    cause: Throwable? = null
) : Exception(message, cause) {

    enum class Type {
        /** [ConversationBuilder.accept] or [ConversationBuilder.finish] was called after finish. */
        ALREADY_COMPLETED,

        /** finish was called with an invalid duration (negative). */
        INVALID_TIMING
    }
}
