package com.smritilens.re_lens.data.mapper

import com.smritilens.re_lens.core.memory.reminder.ReminderDraft
import com.smritilens.re_lens.core.model.PatientResponse
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.model.RepeatRule
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [ReminderMapper]: the approved persistence defaults and
 * the deterministic, conversation-derived `reminderId`.
 */
class ReminderMapperTest {

    private val draft = ReminderDraft(
        title = "Take medicine",
        description = null,
        scheduledTime = LocalDateTime.of(2026, 8, 11, 21, 0)
    )

    @Test
    fun toEntity_appliesApprovedDefaults() {
        val entity = ReminderMapper.toEntity(draft, "conv-1")

        assertEquals(RepeatRule.ONCE, entity.repeatRule)
        assertEquals(ReminderStatus.ACTIVE, entity.status)
        assertEquals(PatientResponse.NOT_ASKED, entity.patientResponse)
        assertEquals(false, entity.addedByCaregiver)
        assertEquals(null, entity.medicineTag)
        assertEquals(null, entity.description)
        assertEquals("Take medicine", entity.title)
        assertEquals(LocalDateTime.of(2026, 8, 11, 21, 0), entity.reminderTime)
    }

    @Test
    fun toEntity_derivesDeterministicUuid() {
        val first = ReminderMapper.toEntity(draft, "conv-1")
        val second = ReminderMapper.toEntity(draft, "conv-1")

        assertEquals(first.reminderId, second.reminderId)
        assertTrue(
            first.reminderId.matches(
                Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
            )
        )
    }

    @Test
    fun toEntity_differentConversationYieldsDifferentId() {
        val convOne = ReminderMapper.toEntity(draft, "conv-1")
        val convTwo = ReminderMapper.toEntity(draft, "conv-2")

        assertNotEquals(convOne.reminderId, convTwo.reminderId)
    }

    @Test
    fun toEntity_titleDifferenceYieldsDifferentId() {
        val original = ReminderMapper.toEntity(draft, "conv-1")
        val retitled = ReminderMapper.toEntity(draft.copy(title = "Take tablets"), "conv-1")

        assertNotEquals(original.reminderId, retitled.reminderId)
    }
}
