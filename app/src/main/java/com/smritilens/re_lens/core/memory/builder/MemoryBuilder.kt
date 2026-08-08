package com.smritilens.re_lens.core.memory.builder

import com.smritilens.re_lens.core.memory.ConversationSummary
import com.smritilens.re_lens.core.memory.KeywordExtractionResult

/**
 * Builds a domain-level [MemoryDraft] from a summarized conversation.
 *
 * The builder combines a Task 4.1 [ConversationSummary] and a Task 4.2
 * [KeywordExtractionResult] into an immutable [MemoryDraft] — it never persists,
 * never touches Room, repositories, Firebase, the camera, Vosk or Gemma, and it
 * does not create a final `MemoryEntity` (that is Task 4.4's repository).
 *
 * Determinism: for the same inputs (including a fixed [MemoryIdGenerator]), the
 * builder returns equivalent drafts; only the generated `memoryId` is
 * intentionally variable. The timestamp ([MemoryDraft.dateTime]) is preserved
 * from the summary's `generatedAt`, so no clock seam is required.
 */
interface MemoryBuilder {

    /**
     * Builds a [MemoryDraft] from [summary] and [keywords].
     *
     * @param summary the conversation summary; its `title`, `summary` and
     *   `generatedAt` are used
     * @param keywords the extracted keywords/entities to convert into the
     *   searchable keyword representation
     * @param metadata optional context (person id, location, importance,
     *   source, positive flag)
     * @return a [MemoryBuildResult.Success] with the immutable draft, or a
     *   typed [MemoryBuildResult.Failure]
     */
    fun build(
        summary: ConversationSummary,
        keywords: KeywordExtractionResult,
        metadata: MemoryBuildMetadata = MemoryBuildMetadata()
    ): MemoryBuildResult
}