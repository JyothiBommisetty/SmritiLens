package com.smritilens.re_lens.core.conversation

/**
 * Optional descriptive metadata attached to a [ConversationArtifact].
 *
 * A pure container: the builder copies it verbatim into the artifact and
 * performs no analysis on it.
 */
data class ConversationMetadata(
    val title: String? = null,
    val speaker: String? = null,
    val notes: String? = null
)
