package com.smritilens.re_lens.core.sync

import java.time.LocalDateTime

/** Whether caregiver sync can currently deliver data. */
enum class SyncAvailability { AVAILABLE, UNAVAILABLE }

/** Read-only view of the caregiver sync state shown in Settings. */
data class SyncStatus(
    val availability: SyncAvailability,
    val lastSyncedAt: LocalDateTime?,
    val itemsSynced: Int,
    val conflictsResolved: Int,
    val message: String
)

/**
 * Records and exposes the caregiver sync state. With no transport bound the
 * status honestly remains [SyncAvailability.UNAVAILABLE] until a real
 * transport exists and a delivery succeeds.
 */
interface SyncStatusStore {
    fun snapshot(): SyncStatus
    fun recordSuccess(result: SyncResult)
    fun recordUnavailable(message: String)
}

/** In-memory [SyncStatusStore]; process-lifetime status is all a local feature needs. */
class InMemorySyncStatusStore(
    initialStatus: SyncStatus = DEFAULT_STATUS
) : SyncStatusStore {

    private var current: SyncStatus = initialStatus

    override fun snapshot(): SyncStatus = current

    override fun recordSuccess(result: SyncResult) {
        current = SyncStatus(
            availability = SyncAvailability.AVAILABLE,
            lastSyncedAt = result.lastSyncedAt,
            itemsSynced = result.itemsSynced,
            conflictsResolved = result.conflictsResolved,
            message = "Last sync completed successfully."
        )
    }

    override fun recordUnavailable(message: String) {
        current = DEFAULT_STATUS.copy(message = message)
    }

    private companion object {
        val DEFAULT_STATUS = SyncStatus(
            availability = SyncAvailability.UNAVAILABLE,
            lastSyncedAt = null,
            itemsSynced = 0,
            conflictsResolved = 0,
            message = "Caregiver sync is not configured yet."
        )
    }
}
