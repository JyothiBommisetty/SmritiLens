package com.smritilens.re_lens.core.memory.pipeline

import com.smritilens.re_lens.core.conversation.ConversationLanguage
import com.smritilens.re_lens.data.local.entity.MemoryEntity

/**
 * Successful outcome of processing one
 * [com.smritilens.re_lens.core.conversation.ConversationArtifact] through
 * [ConversationMemoryPipeline].
 *
 * @property conversationId provenance: the source conversation's id. Not
 *   persisted — `MemoryEntity` has no column for it.
 * @property startTime provenance: wall-clock time the conversation began,
 *   UTC ms. Not persisted.
 * @property endTime provenance: wall-clock time the conversation ended,
 *   UTC ms. Not persisted.
 * @property durationMillis provenance: recording duration. Not persisted.
 * @property language provenance: the transcript's language. Not persisted.
 * @property memory the authoritative persisted row. Its `memoryId` is the
 *   memory identity — the repository `insert` rowid (`Long`) is intentionally
 *   not exposed.
 */
data class ConversationMemoryPipelineResult(
    val conversationId: String,
    val startTime: Long,
    val endTime: Long,
    val durationMillis: Long,
    val language: ConversationLanguage,
    val memory: MemoryEntity
)