package com.smritilens.re_lens.core.ai.models

import java.time.LocalDateTime

data class SyncResult(
    val lastSyncedAt: LocalDateTime,
    val itemsSynced: Int,
    val conflictsResolved: Int
)
