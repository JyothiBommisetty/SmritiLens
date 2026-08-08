package com.smritilens.re_lens.core.memory.builder

import com.smritilens.re_lens.core.memory.ConversationSummary
import com.smritilens.re_lens.core.memory.KeywordExtractionResult
import com.smritilens.re_lens.core.model.SourceType
import java.time.Instant
import java.time.ZoneOffset
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Deterministic [MemoryBuilder] implementation.
 *
 * Validation order: source type, then title, then summary, then person id, then
 * importance score. The produced [MemoryDraft] pins [SourceType.CONVERSATION],
 * derives `isPendingReview` from the presence of a person id, preserves the
 * conversation timestamp and applies [DEFAULT_IMPORTANCE_SCORE] when none is
 * supplied. It performs no persistence of any kind.
 */
@Singleton
class MemoryBuilderImpl @Inject constructor(
    private val idGenerator: MemoryIdGenerator
) : MemoryBuilder {

    override fun build(
        summary: ConversationSummary,
        keywords: KeywordExtractionResult,
        metadata: MemoryBuildMetadata
    ): MemoryBuildResult {
        if (metadata.sourceType != SourceType.CONVERSATION) {
            return failure(
                MemoryBuildException.Reason.UNSUPPORTED_SOURCE,
                "Only conversation-derived memories are supported here."
            )
        }
        if (summary.title.isBlank()) {
            return failure(
                MemoryBuildException.Reason.MISSING_TITLE,
                "Cannot build a memory from a summary with no title."
            )
        }
        if (summary.summary.isBlank()) {
            return failure(
                MemoryBuildException.Reason.EMPTY_SUMMARY,
                "Cannot build a memory from an empty summary."
            )
        }
        val personId = metadata.personId
        if (personId != null && personId.isBlank()) {
            return failure(
                MemoryBuildException.Reason.INVALID_PERSON_ID,
                "Person id must not be blank when supplied."
            )
        }
        val importance = metadata.importanceScore
        if (importance != null && (importance < 0f || importance > 1f)) {
            return failure(
                MemoryBuildException.Reason.INVALID_IMPORTANCE_SCORE,
                "Importance score must be within 0f..1f."
            )
        }

        val draft = MemoryDraft(
            memoryId = idGenerator.generate(),
            personId = personId,
            title = summary.title.trim(),
            summary = summary.summary.trim(),
            keywords = keywords.keywords.map { it.word }.distinct().sorted(),
            dateTime = Instant.ofEpochMilli(summary.generatedAt)
                .atZone(ZoneOffset.UTC)
                .toLocalDateTime(),
            location = metadata.location,
            importanceScore = importance ?: DEFAULT_IMPORTANCE_SCORE,
            sourceType = SourceType.CONVERSATION,
            isPendingReview = personId == null,
            isPositiveMemory = metadata.isPositiveMemory
        )
        return MemoryBuildResult.Success(draft)
    }

    private fun failure(reason: MemoryBuildException.Reason, message: String): MemoryBuildResult.Failure =
        MemoryBuildResult.Failure(MemoryBuildException(reason, message))

    companion object {
        /** Neutral importance used when the caller does not supply a score. */
        const val DEFAULT_IMPORTANCE_SCORE: Float = 0.5f
    }
}