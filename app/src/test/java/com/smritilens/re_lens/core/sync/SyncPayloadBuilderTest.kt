package com.smritilens.re_lens.core.sync

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPayloadBuilderTest {

    private val builder = SyncPayloadBuilder()

    private val memory = SyncItem.Memory(
        id = "m-2",
        summary = "Walk in the park",
        keywords = listOf("park"),
        occurredAt = LocalDateTime.of(2026, 8, 1, 10, 0)
    )

    private val person = SyncItem.UnknownPerson(
        id = "u-1",
        conversationSummary = "Met a neighbour",
        capturedAt = LocalDateTime.of(2026, 8, 1, 11, 0)
    )

    private val reminder = SyncItem.Reminder(
        id = "r-3",
        title = "Take medicine",
        reminderTime = LocalDateTime.of(2026, 8, 1, 12, 0),
        status = "PENDING"
    )

    @Test
    fun `itemsFrom orders by type then id`() {
        val items = builder.itemsFrom(
            SyncSnapshot(
                memories = listOf(memory),
                unknownPeople = listOf(person),
                reminders = listOf(reminder)
            )
        )
        assertEquals(
            listOf<SyncItem>(memory, person, reminder),
            items
        )
    }

    @Test
    fun `itemsFrom sorts within a type by id`() {
        val b = SyncItem.Memory("m-1", "First", emptyList(), LocalDateTime.now())
        val a = SyncItem.Memory("m-0", "Zero", emptyList(), LocalDateTime.now())
        val items = builder.itemsFrom(SyncSnapshot(memories = listOf(b, a)))
        assertEquals(listOf(a, b), items)
    }

    @Test
    fun `build frames the payload with the given metadata`() {
        val createdAt = LocalDateTime.of(2026, 8, 2, 9, 0)
        val payload = builder.build(
            payloadId = "p-1",
            patientDeviceId = "patient-a",
            caregiverDeviceId = "caregiver-b",
            createdAt = createdAt,
            items = listOf(reminder, memory)
        )
        assertEquals("p-1", payload.payloadId)
        assertEquals("patient-a", payload.patientDeviceId)
        assertEquals("caregiver-b", payload.caregiverDeviceId)
        assertEquals(createdAt, payload.createdAt)
        assertEquals(2, payload.items.size)
        assertTrue(payload.items[0] is SyncItem.Memory)
        assertTrue(payload.items[1] is SyncItem.Reminder)
    }
}
