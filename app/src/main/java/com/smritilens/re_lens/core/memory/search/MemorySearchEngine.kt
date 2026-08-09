package com.smritilens.re_lens.core.memory.search

/**
 * Deterministic search over the locally persisted memories.
 *
 * Implementations must query exclusively through
 * [com.smritilens.re_lens.domain.repository.MemoryRepository] (never the DAO),
 * must never modify memories, and must return an empty list for an empty
 * database or an unconstrained query instead of failing.
 *
 * The engine is read-only and side-effect free with respect to storage.
 */
interface MemorySearchEngine {

    /**
     * Searches persisted memories against [query].
     *
     * All filters are optional and combined with AND. Results are ranked by
     * deterministic relevance (see `docs/memory_search.md`) and capped by
     * [MemorySearchQuery.limit].
     *
     * @throws MemorySearchException on invalid input (e.g. `startDate` after
     *   `endDate`, or a `limit < 1`).
     */
    suspend fun search(query: MemorySearchQuery): List<MemorySearchResult>
}