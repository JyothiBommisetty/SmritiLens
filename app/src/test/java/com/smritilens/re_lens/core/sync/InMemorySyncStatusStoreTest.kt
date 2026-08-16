package com.smritilens.re_lens.core.sync

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class InMemorySyncStatusStoreTest {

    @Test
    fun `starts unavailable with no sync history`() {
        val store = InMemorySyncStatusStore()
        val status = store.snapshot()
        assertEquals(SyncAvailability.UNAVAILABLE, status.availability)
        assertEquals(null, status.lastSyncedAt)
        assertEquals(0, status.itemsSynced)
    }

    @Test
    fun `recordSuccess flips availability and records the result`() {
        val store = InMemorySyncStatusStore()
        val at = LocalDateTime.of(2026, 8, 2, 12, 0)
        store.recordSuccess(SyncResult(lastSyncedAt = at, itemsSynced = 5, conflictsResolved = 2))

        val status = store.snapshot()
        assertEquals(SyncAvailability.AVAILABLE, status.availability)
        assertEquals(at, status.lastSyncedAt)
        assertEquals(5, status.itemsSynced)
        assertEquals(2, status.conflictsResolved)
    }

    @Test
    fun `recordUnavailable resets to unavailable`() {
        val store = InMemorySyncStatusStore()
        store.recordSuccess(SyncResult(LocalDateTime.now(), 3, 0))
        store.recordUnavailable("Sync failed.")

        val status = store.snapshot()
        assertEquals(SyncAvailability.UNAVAILABLE, status.availability)
        assertEquals(null, status.lastSyncedAt)
        assertEquals(0, status.itemsSynced)
        assertEquals("Sync failed.", status.message)
    }
}
