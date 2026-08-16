package com.smritilens.re_lens.core.sync

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConflictResolverTest {

    private val resolver = ConflictResolver()

    private val t1 = LocalDateTime.of(2026, 8, 1, 10, 0)
    private val t2 = t1.plusHours(1)

    private fun item(id: String, at: LocalDateTime, data: String) =
        VersionedItem(id = id, updatedAt = at, data = data)

    @Test
    fun `no conflict when timestamps match`() {
        assertFalse(
            resolver.hasConflict(item("m", t1, "v1"), item("m", t1, "v2"))
        )
    }

    @Test
    fun `no conflict when content matches despite different timestamps`() {
        assertFalse(
            resolver.hasConflict(item("m", t1, "same"), item("m", t2, "same"))
        )
    }

    @Test
    fun `conflict only when both timestamp and content differ`() {
        assertTrue(
            resolver.hasConflict(item("m", t1, "v1"), item("m", t2, "v2"))
        )
    }

    @Test
    fun `resolve picks the later writer`() {
        val resolved = resolver.resolve(
            item("m", t1, "old"),
            item("m", t2, "new"),
            SyncParty.PATIENT
        )
        assertEquals("new", resolved.data)
    }

    @Test
    fun `resolve picks the later writer regardless of preference`() {
        val resolved = resolver.resolve(
            item("m", t2, "new"),
            item("m", t1, "old"),
            SyncParty.CAREGIVER
        )
        assertEquals("new", resolved.data)
    }

    @Test
    fun `resolve breaks ties toward the preferred party`() {
        val local = item("m", t1, "local")
        val remote = item("m", t1, "remote")

        val forPatient = resolver.resolve(local, remote, SyncParty.PATIENT)
        val forCaregiver = resolver.resolve(local, remote, SyncParty.CAREGIVER)

        assertEquals("local", forPatient.data)
        assertEquals("remote", forCaregiver.data)
    }
}
