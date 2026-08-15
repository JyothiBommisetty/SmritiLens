package com.smritilens.re_lens.feature.storage

import com.smritilens.re_lens.core.storage.StorageCategoryUsage

/**
 * Display-safe state for the Storage screen. Never exposes files, exceptions,
 * DAO objects or repository details.
 */
sealed interface StorageUiState {
    data object Loading : StorageUiState

    /**
     * @param categories measured footprint per storage category.
     * @param orphanedCount capture files on disk with no database reference.
     * @param orphanedBytes disk space used by those orphaned files.
     * @param isPurgeInProgress true while a purge write is in flight.
     * @param purgeResult outcome of the most recent purge (cleared on the next
     *   [refresh]).
     * @param error a fixed, safe message when a purge fails.
     */
    data class Ready(
        val categories: List<StorageCategoryUsage>,
        val orphanedCount: Int,
        val orphanedBytes: Long,
        val isPurgeInProgress: Boolean = false,
        val purgeResult: StoragePurgeResult? = null,
        val error: String? = null
    ) : StorageUiState

    data class Error(val message: String) : StorageUiState

    data class StoragePurgeResult(
        val removedCount: Int,
        val removedBytes: Long,
        val failedCount: Int
    )
}
