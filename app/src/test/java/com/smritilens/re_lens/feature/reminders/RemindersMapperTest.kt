package com.smritilens.re_lens.feature.reminders

import com.smritilens.re_lens.core.model.PatientResponse
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.model.RepeatRule
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure-JVM tests for [RemindersMapper]. The expected time text is derived from
 * the same locale-aware `h:mm a` pattern so it is deterministic under any
 * default locale, mirroring [com.smritilens.re_lens.feature.home.HomeMemoryMapper].
 */
class RemindersMapperTest {

    @Test
    fun mapsAllFieldsToItem() {
        val entity = reminder(
            reminderId = "rem-1",
            title = "Take Lisinopril",
            reminderTime = LocalDateTime.of(2026, 1, 10, 18, 30)
        )

        val item = RemindersMapper.toItem(entity)

        assertEquals("rem-1", item.reminderId)
        assertEquals("Take Lisinopril", item.title)
        assertEquals(expectedTimeText(18, 30), item.timeText)
        assertEquals(ReminderStatus.ACTIVE, item.status)
    }

    @Test
    fun timeUsesHourMinuteAmPmPattern() {
        val entity = reminder(
            reminderId = "rem-1",
            reminderTime = LocalDateTime.of(2026, 1, 10, 6, 5)
        )

        assertEquals(expectedTimeText(6, 5), RemindersMapper.toItem(entity).timeText)
    }

    @Test
    fun statusPassesThroughForEveryStatus() {
        ReminderStatus.entries.forEach { status ->
            val item = RemindersMapper.toItem(reminder(reminderId = "rem-$status", status = status))

            assertEquals(status, item.status)
        }
    }

    @Test
    fun optionalFieldsDoNotChangeMappedItem() {
        val plain = RemindersMapper.toItem(reminder("rem-1"))
        val tagged = RemindersMapper.toItem(
            reminder(
                reminderId = "rem-1",
                medicineTag = "Lisinopril",
                description = "With breakfast"
            )
        )

        assertEquals(plain, tagged)
    }

    private fun expectedTimeText(hour: Int, minute: Int): String =
        LocalDateTime.of(2026, 1, 10, hour, minute)
            .format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))

    private fun reminder(
        reminderId: String,
        title: String = "Take $reminderId",
        reminderTime: LocalDateTime = LocalDateTime.of(2026, 1, 10, 18, 30),
        status: ReminderStatus = ReminderStatus.ACTIVE,
        medicineTag: String? = null,
        description: String? = null
    ): ReminderEntity = ReminderEntity(
        reminderId = reminderId,
        title = title,
        description = description,
        reminderTime = reminderTime,
        repeatRule = RepeatRule.ONCE,
        status = status,
        medicineTag = medicineTag,
        patientResponse = PatientResponse.NOT_ASKED,
        addedByCaregiver = true
    )
}
