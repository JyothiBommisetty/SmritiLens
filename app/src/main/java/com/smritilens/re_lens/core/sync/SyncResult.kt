package com.smritilens.re_lens.core.sync

import java.time.LocalDateTime

/**
 * Outcome of one [com.smritilens.re_lens.core.ai.contracts.SyncEngine.sync]
 * pass: when the last successful sync happened, how many items were
 * transferred and how many conflicting records needed resolution.
 */
data class SyncResult(
    val lastSyncedAt: LocalDateTime,
    val itemsSynced: Int,
    val conflictsResolved: Int
)
