package com.smritilens.re_lens.core.memory

/**
 * A single entry of the deduplicated keyword index.
 *
 * [word] is the lowercase normalized term, [type] its best-known category and
 * [mentions] the number of occurrences in the summary. The engine orders the
 * index deterministically: mentions descending, then [word] ascending.
 */
data class ExtractedKeyword(
    val word: String,
    val type: ExtractedEntityType,
    val mentions: Int
)
