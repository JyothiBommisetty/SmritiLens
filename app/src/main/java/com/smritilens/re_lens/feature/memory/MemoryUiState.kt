package com.smritilens.re_lens.feature.memory

import com.smritilens.re_lens.core.memory.search.MemorySearchResult

/**
 * State of the memory search screen.
 *
 * - [Idle]: no search performed yet (or the query was cleared).
 * - [Loading]: a search is in flight.
 * - [Success]: ranked [results] for [query], exactly as returned by
 *   `MemorySearchEngine` (ordering preserved; never re-ranked here).
 *   [Success.isRepeatedQuery] flags a query that repeated a recently asked
 *   question, driving a gentle informational banner in the UI.
 * - [Empty]: [query] matched no memories.
 * - [Error]: a safe, user-facing [message] (no internal details).
 */
sealed interface MemoryUiState {
    data object Idle : MemoryUiState

    data object Loading : MemoryUiState

    data class Success(
        val results: List<MemorySearchResult>,
        val query: String,
        val isRepeatedQuery: Boolean = false
    ) : MemoryUiState

    data class Empty(
        val query: String
    ) : MemoryUiState

    data class Error(
        val message: String
    ) : MemoryUiState
}
