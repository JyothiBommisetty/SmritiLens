package com.smritilens.re_lens.core.memory.question

/**
 * Outcome of a repeated-question detection pass.
 *
 * [isRepeated] is `true` when the highest similarity among the eligible recent
 * question logs is `>= similarityThreshold`. When `false`, the match fields are
 * `null` and [similarityScore] holds the highest similarity found (which was
 * below the threshold), or `0.0` when there was no recent question at all.
 */
data class RepeatedQuestionResult(
    val isRepeated: Boolean,
    val normalizedQuery: String,
    val matchedQuestionId: String?,
    val matchedQuery: String?,
    val similarityScore: Double,
    val repeatCount: Int,
    val windowMillis: Long
)