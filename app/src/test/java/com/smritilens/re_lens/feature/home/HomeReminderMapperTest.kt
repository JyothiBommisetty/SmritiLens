package com.smritilens.re_lens.feature.home

import com.smritilens.re_lens.core.model.PatientResponse
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.model.RepeatRule
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pure-JVM tests for [HomeReminderMapper]. All dates are fixed values; the
 * selector never reads the system clock, so assertions are deterministic.
 */
class HomeReminderMapperTest {

    private val now = LocalDateTime.of(2026, 1, 10, 12, 0)

    @Test
    fun emptyList_returnsNull() {
        assertNull(HomeReminderMapper.nextReminder(emptyList(), now))
    }

    @Test
    fun noActiveReminders_returnsNull() {
        val reminders = listOf(
            reminder("completed", ReminderStatus.COMPLETED, now.plusHours(1)),
            reminder("dismissed", ReminderStatus.DISMISSED, now.minusHours(1)),
            reminder("cancelled", ReminderStatus.CANCELLED, now.plusHours(2))
        )

        assertNull(HomeReminderMapper.nextReminder(reminders, now))
    }

    @Test
    fun earliestFutureActiveReminderWins() {
        val reminders = listOf(
            reminder("later", ReminderStatus.ACTIVE, now.plusHours(3)),
            reminder("earlier", ReminderStatus.ACTIVE, now.plusHours(1)),
            reminder("middle", ReminderStatus.ACTIVE, now.plusHours(2))
        )

        assertEquals("earlier", HomeReminderMapper.nextReminder(reminders, now)?.reminderId)
    }

    @Test
    fun pastActiveRemindersSkippedWhenFutureExists() {
        val reminders = listOf(
            reminder("past", ReminderStatus.ACTIVE, now.minusHours(2)),
            reminder("future", ReminderStatus.ACTIVE, now.plusHours(1))
        )

        assertEquals("future", HomeReminderMapper.nextReminder(reminders, now)?.reminderId)
    }

    @Test
    fun exactlyNowActiveReminderIsCandidate() {
        val reminders = listOf(
            reminder("at-now", ReminderStatus.ACTIVE, now),
            reminder("later", ReminderStatus.ACTIVE, now.plusHours(1))
        )

        assertEquals("at-now", HomeReminderMapper.nextReminder(reminders, now)?.reminderId)
    }

    @Test
    fun allActiveInPast_returnsEarliestActiveOverall() {
        val reminders = listOf(
            reminder("older", ReminderStatus.ACTIVE, now.minusDays(2)),
            reminder("yesterday", ReminderStatus.ACTIVE, now.minusDays(1)),
            reminder("recent", ReminderStatus.ACTIVE, now.minusHours(1))
        )

        assertEquals("older", HomeReminderMapper.nextReminder(reminders, now)?.reminderId)
    }

    @Test
    fun mixedStatuses_futureActiveWins() {
        val reminders = listOf(
            reminder("future-active", ReminderStatus.ACTIVE, now.plusHours(1)),
            reminder("future-completed", ReminderStatus.COMPLETED, now.plusMinutes(30)),
            reminder("past-active", ReminderStatus.ACTIVE, now.minusHours(1))
        )

        assertEquals("future-active", HomeReminderMapper.nextReminder(reminders, now)?.reminderId)
    }

    @Test
    fun duplicateFutureTimes_earliestReminderIdWins() {
        val reminders = listOf(
            reminder("b-same-time", ReminderStatus.ACTIVE, now.plusHours(1)),
            reminder("a-same-time", ReminderStatus.ACTIVE, now.plusHours(1))
        )

        assertEquals("a-same-time", HomeReminderMapper.nextReminder(reminders, now)?.reminderId)
    }

    @Test
    fun duplicatePastTimes_earliestReminderIdWins() {
        val reminders = listOf(
            reminder("z-same-time", ReminderStatus.ACTIVE, now.minusHours(1)),
            reminder("y-same-time", ReminderStatus.ACTIVE, now.minusHours(1))
        )

        assertEquals("y-same-time", HomeReminderMapper.nextReminder(reminders, now)?.reminderId)
    }

    @Test
    fun titleTimeAndStatusMapToDashboardItemInputs() {
        val reminders = listOf(
            reminder("rem-1", ReminderStatus.ACTIVE, now.plusHours(2), title = "Take Lisinopril")
        )

        val selected = HomeReminderMapper.nextReminder(reminders, now)

        assertEquals("Take Lisinopril", selected?.title)
        assertEquals(now.plusHours(2), selected?.reminderTime)
        assertEquals(ReminderStatus.ACTIVE, selected?.status)
    }

    private fun reminder(
        reminderId: String,
        status: ReminderStatus,
        reminderTime: LocalDateTime,
        title: String = "Take $reminderId"
    ): ReminderEntity = ReminderEntity(
        reminderId = reminderId,
        title = title,
        description = null,
        reminderTime = reminderTime,
        repeatRule = RepeatRule.ONCE,
        status = status,
        medicineTag = null,
        patientResponse = PatientResponse.NOT_ASKED,
        addedByCaregiver = true
    )
}
