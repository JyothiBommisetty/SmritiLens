package com.smritilens.re_lens.core.reminder

import com.smritilens.re_lens.core.model.PatientResponse
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.model.RepeatRule
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Pure-JVM tests for [ReminderNotificationContent]. The mapping is
 * deterministic and never reads the system clock or locale, so assertions are
 * stable under any test environment.
 */
class ReminderNotificationContentTest {

    @Test
    fun genericReminder_usesTitleAndEmptyBody() {
        val content = ReminderNotificationContent.content(
            reminder(title = "Take a walk", description = null, medicineTag = null)
        )

        assertEquals("Take a walk", content.title)
        assertEquals("", content.body)
    }

    @Test
    fun medicineReminder_includesMedicineName() {
        val content = ReminderNotificationContent.content(
            reminder(title = "Medicine time", medicineTag = "Aspirin", description = null)
        )

        assertEquals("Medicine: Aspirin", content.body)
    }

    @Test
    fun medicineAndDescription_bothIncluded() {
        val content = ReminderNotificationContent.content(
            reminder(
                title = "Medicine time",
                medicineTag = "Lisinopril",
                description = "Take with breakfast"
            )
        )

        assertEquals("Medicine: Lisinopril\nTake with breakfast", content.body)
    }

    @Test
    fun blankDescription_producesNoDescriptionLine() {
        val content = ReminderNotificationContent.content(
            reminder(title = "Reminder", medicineTag = "Aspirin", description = "   ")
        )

        assertEquals("Medicine: Aspirin", content.body)
    }

    @Test
    fun blankTitle_usesFallback() {
        val content = ReminderNotificationContent.content(
            reminder(title = "   ", description = null, medicineTag = null)
        )

        assertEquals(ReminderNotificationContent.DEFAULT_TITLE, content.title)
    }

    @Test
    fun titleIsTrimmed() {
        val content = ReminderNotificationContent.content(
            reminder(title = "  Take a walk  ", description = null, medicineTag = null)
        )

        assertEquals("Take a walk", content.title)
    }

    @Test
    fun bodyNeverContainsEmptyLine() {
        val content = ReminderNotificationContent.content(
            reminder(title = "Reminder", medicineTag = "  ", description = "")
        )

        assertFalse(content.body.contains("\n"))
        assertEquals("", content.body)
    }

    @Test
    fun channelConstantsAreStable() {
        assertEquals("reminder_notifications", ReminderNotificationContent.CHANNEL_ID)
        assertEquals("Reminders", ReminderNotificationContent.CHANNEL_NAME)

        val content = ReminderNotificationContent.content(reminder(title = "Reminder"))
        assertEquals(ReminderNotificationContent.CHANNEL_ID, content.channelId)
        assertEquals(ReminderNotificationContent.CHANNEL_NAME, content.channelName)
    }

    private fun reminder(
        title: String = "Take medication",
        medicineTag: String? = null,
        description: String? = null
    ): ReminderEntity = ReminderEntity(
        reminderId = "rem-1",
        title = title,
        description = description,
        reminderTime = LocalDateTime.of(2026, 1, 10, 9, 0),
        repeatRule = RepeatRule.ONCE,
        status = ReminderStatus.ACTIVE,
        medicineTag = medicineTag,
        patientResponse = PatientResponse.NOT_ASKED,
        addedByCaregiver = false
    )
}
