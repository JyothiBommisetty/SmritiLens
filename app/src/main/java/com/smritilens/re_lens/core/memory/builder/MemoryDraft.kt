package com.smritilens.re_lens.core.memory.builder

import com.smritilens.re_lens.core.model.SourceType
import java.time.LocalDateTime

/**
 * Immutable domain draft of a memory, ready to be persisted by a future
 * repository (Task 4.4).
 *
 * Produced by a [MemoryBuilder] from a Task 4.1 [com.smritilens.re_lens.core.memory.ConversationSummary]
 * and a Task 4.2 [com.smritilens.re_lens.core.memory.KeywordExtractionResult]. It contains
 * everything required to construct the `MemoryEntity` of the `memories` table:
 *
 * ```
 * MemoryEntity(memoryId, personId, summary, keywords, dateTime, location,
 *              importanceScore, sourceType, isPendingReview, isPositiveMemory)
 * ```
 *
 * [title] has no Room column today; the repository integration maps it (and
 * the remaining draft fields) onto the entity when it is eventually built.
 *
 * @property memoryId stable identifier (generated, not derived from input)
 * @property personId resolved person, or `null` when the person is unresolved
 * @property title the conversation title, taken from the summary
 * @property summary the prose summary of the conversation
 * @property keywords searchable keyword terms for the memory
 * @property dateTime the conversation timestamp, preserved from the summary
 * @property location optional location of the conversation
 * @property importanceScore importance in `0f..1f`, defaulted when not supplied
 * @property sourceType always [SourceType.CONVERSATION]
 * @property isPendingReview true when the person is unresolved
 * @property isPositiveMemory optional positive-memory flag
 */
data class MemoryDraft(
    val memoryId: String,
    val personId: String?,
    val title: String,
    val summary: String,
    val keywords: List<String>,
    val dateTime: LocalDateTime,
    val location: String?,
    val importanceScore: Float,
    val sourceType: SourceType,
    val isPendingReview: Boolean,
    val isPositiveMemory: Boolean?
)
