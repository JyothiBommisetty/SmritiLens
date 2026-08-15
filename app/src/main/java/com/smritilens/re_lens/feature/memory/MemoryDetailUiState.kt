package com.smritilens.re_lens.feature.memory

/**
 * State of the memory detail screen.
 *
 * - [Loading]: the persisted memory is being read.
 * - [Content]: the memory exists and is rendered through [item].
 * - [NotFound]: the memory id no longer resolves to a persisted row (deleted
 *   between navigation and load, or a stale/unknown id).
 * - [Error]: the load failed for a non-cancellation reason; [message] is a
 *   safe user-facing string with no internal details.
 */
sealed interface MemoryDetailUiState {
    data object Loading : MemoryDetailUiState

    data class Content(
        val item: MemoryDetailItem
    ) : MemoryDetailUiState

    data object NotFound : MemoryDetailUiState

    data class Error(
        val message: String
    ) : MemoryDetailUiState
}
