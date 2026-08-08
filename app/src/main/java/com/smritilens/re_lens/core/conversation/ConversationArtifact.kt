package com.smritilens.re_lens.core.conversation

/**
 * Immutable record of one completed conversation.
 *
 * Produced by a [ConversationBuilder] when a conversation ends. Raw text plus
 * metadata only — no summarization, no keyword extraction, no persistence.
 *
 * @property conversationId unique identifier of the conversation
 * @property startTime wall-clock time the conversation began, UTC ms
 * @property endTime wall-clock time the conversation ended, UTC ms
 * @property durationMillis actual recording duration in milliseconds (excludes
 *   paused time; matches the on-screen elapsed readout)
 * @property fullTranscript the finalized transcript segments joined into one
 *   string
 * @property partialTranscriptHistory every live hypothesis the session emitted,
 *   in order (may contain refinements of the same utterance)
 * @property language the transcript's language
 * @property metadata optional descriptive metadata
 */
data class ConversationArtifact(
    val conversationId: String,
    val startTime: Long,
    val endTime: Long,
    val durationMillis: Long,
    val fullTranscript: String,
    val partialTranscriptHistory: List<String>,
    val language: ConversationLanguage,
    val metadata: ConversationMetadata
)
