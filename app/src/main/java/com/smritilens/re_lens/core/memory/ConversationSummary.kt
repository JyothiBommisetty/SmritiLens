package com.smritilens.re_lens.core.memory

/**
 * Immutable result of summarizing one
 * [com.smritilens.re_lens.core.conversation.ConversationArtifact].
 *
 * Produced by a [SummarizationEngine] directly from the artifact's
 * `fullTranscript`; it performs no keyword extraction, memory creation or
 * persistence.
 *
 * @property title short, human-readable title for the conversation
 * @property summary prose summary of the conversation
 * @property bulletPoints key points drawn from the conversation
 * @property generatedAt wall-clock time the summary was produced, UTC ms
 * @property processingTimeMillis wall-clock milliseconds spent generating it
 * @property modelVersion identifier of the model that produced the summary
 */
data class ConversationSummary(
    val title: String,
    val summary: String,
    val bulletPoints: List<String>,
    val generatedAt: Long,
    val processingTimeMillis: Long,
    val modelVersion: String
)
