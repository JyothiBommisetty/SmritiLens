package com.smritilens.re_lens.feature.memory

import com.smritilens.re_lens.core.memory.search.MemorySearchResult

/**
 * State of the memory search screen.
 *
 * - [Idle]: no search performed yet (or the query was cleared).
 * - [Loading]: a search is in flight.
 * - [Success]: ranked [results] for [query], exactly as returned by
 *   `MemorySearchEngine` (ordering preserved; never re-ranked here).
 *   [Success.repeatCount] and [Success.matchedQuery] are `null` unless the
 *   query repeated a recently asked question; when present they carry the new
 *   repeat count and the matched row's stored query text, driving a gentle
 *   informational banner in the UI.
 * - [Empty]: [query] matched no memories.
 * - [Error]: a safe, user-facing [message] (no internal details).
 */
sealed interface MemoryUiState {
    data object Idle : MemoryUiState

    data object Loading : MemoryUiState

    data class Success(
        val results: List<MemorySearchResult>,
        val query: String,
        val repeatCount: Int? = null,
        val matchedQuery: String? = null
    ) : MemoryUiState

    data class Empty(
        val query: String
    ) : MemoryUiState

    data class Error(
        val message: String
    ) : MemoryUiState
}
