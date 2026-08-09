package com.smritilens.re_lens.core.memory.search

import com.smritilens.re_lens.data.local.entity.MemoryEntity

/**
 * One ranked match produced by [MemorySearchEngine.search].
 *
 * @property memory the persisted memory, as returned by the authoritative
 *   [com.smritilens.re_lens.domain.repository.MemoryRepository] (Room
 *   `MemoryEntity`). The repository contract is the only source of reads and
 *   no domain `Memory` model exists in the read path yet.
 * @property matchReason the highest-priority reason this memory satisfied the
 *   query (see [MemoryMatchReason]).
 * @property relevanceScore deterministic score; higher ranks first.
 * @property matchedKeywords the memory's own stored keyword terms that matched
 *   (exact, partial, or via the keyword filter), as stored and sorted. Empty
 *   when the match did not involve keywords.
 */
data class MemorySearchResult(
    val memory: MemoryEntity,
    val matchReason: MemoryMatchReason,
    val relevanceScore: Float,
    val matchedKeywords: List<String>
)

/**
 * Why a memory matched, ordered from strongest to weakest. The score base for
 * each reason is defined by [MemorySearchEngineImpl] and documented in
 * `docs/memory_search.md`.
 */
enum class MemoryMatchReason {
    /** At least one exact keyword match (or keyword-filter match). */
    KEY_MATCH,

    /** The memory belongs to the queried person. */
    PERSON_MATCH,

    /** A query token matched the summary or location text. */
    SUMMARY_MATCH,

    /** Only partial keyword matches (no exact keyword match). */
    PARTIAL_KEYWORD_MATCH,

    /** The memory matched only through the date range. */
    DATE_MATCH,

    /** No filters applied; every memory matches. */
    UNRESTRICTED
}