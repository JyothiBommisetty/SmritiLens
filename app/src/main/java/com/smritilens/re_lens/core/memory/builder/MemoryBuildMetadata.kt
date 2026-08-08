package com.smritilens.re_lens.core.memory.builder

import com.smritilens.re_lens.core.model.SourceType

/**
 * Optional context for [MemoryBuilder.build].
 *
 * All fields default to their neutral value; the builder applies safe defaults
 * for anything not supplied ([MemoryBuilderImpl.DEFAULT_IMPORTANCE_SCORE],
 * [SourceType.CONVERSATION]) and derives [MemoryDraft.isPendingReview] from
 * [personId].
 *
 * @property personId the resolved person id, or `null` for an unresolved person
 * @property location optional location of the conversation
 * @property importanceScore optional importance in `0f..1f`
 * @property sourceType the memory source; only [SourceType.CONVERSATION] is
 *   supported by this builder
 * @property isPositiveMemory optional positive-memory flag
 */
data class MemoryBuildMetadata(
    val personId: String? = null,
    val location: String? = null,
    val importanceScore: Float? = null,
    val sourceType: SourceType = SourceType.CONVERSATION,
    val isPositiveMemory: Boolean? = null
)
