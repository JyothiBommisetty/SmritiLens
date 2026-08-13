package com.smritilens.re_lens.core.reminder

import com.smritilens.re_lens.core.model.PatientResponse
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.model.RepeatRule
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pure-JVM tests for [ReminderScheduler]. All dates are fixed values; the
 * scheduler never reads the system clock, so assertions are deterministic.
 */
class ReminderSchedulerTest {

    private val now = LocalDateTime.of(2026, 1, 10, 12, 0)

    @Test
    fun futureOnce_returnsItsTime() {
        val reminder = reminder(reminderTime = now.plusHours(1))

        assertEquals(now.plusHours(1), ReminderScheduler.nextFireTime(reminder, now))
    }

    @Test
    fun pastOnce_returnsNull() {
        val reminder = reminder(reminderTime = now.minusHours(1))

        assertNull(ReminderScheduler.nextFireTime(reminder, now))
    }

    @Test
    fun exactNowOnce_returnsNull() {
        val reminder = reminder(reminderTime = now)

        assertNull(ReminderScheduler.nextFireTime(reminder, now))
    }

    @Test
    fun dailyBeforeTodaysOccurrence_firesToday() {
        val reminder = reminder(
            repeatRule = RepeatRule.DAILY,
            reminderTime = now.minusDays(2).withHour(18).withMinute(0)
        )

        assertEquals(
            now.toLocalDate().atTime(18, 0),
            ReminderScheduler.nextFireTime(reminder, now)
        )
    }

    @Test
    fun dailyAfterTodaysOccurrence_firesTomorrow() {
        val reminder = reminder(
            repeatRule = RepeatRule.DAILY,
            reminderTime = now.minusDays(2).withHour(9).withMinute(0)
        )

        assertEquals(
            now.toLocalDate().plusDays(1).atTime(9, 0),
            ReminderScheduler.nextFireTime(reminder, now)
        )
    }

    @Test
    fun dailyFutureBaseTime_returnsBaseTimeFirst() {
        val reminder = reminder(
            repeatRule = RepeatRule.DAILY,
            reminderTime = now.plusDays(1).withHour(18).withMinute(0)
        )

        assertEquals(now.plusDays(1).withHour(18).withMinute(0), ReminderScheduler.nextFireTime(reminder, now))
    }

    @Test
    fun weekly_returnsNextStoredWeekday() {
        // now is Saturday Jan 10, 2026; stored day is Wednesday Jan 7, 2026.
        val reminder = reminder(
            repeatRule = RepeatRule.WEEKLY,
            reminderTime = LocalDateTime.of(2026, 1, 7, 9, 0)
        )

        assertEquals(
            LocalDateTime.of(2026, 1, 14, 9, 0),
            ReminderScheduler.nextFireTime(reminder, now)
        )
    }

    @Test
    fun weekly_sameDayLaterTime_firesLaterToday() {
        // now is Wednesday 12:00; stored time is Wednesday 18:00.
        val nowWed = LocalDateTime.of(2026, 1, 14, 12, 0)
        val reminder = reminder(
            repeatRule = RepeatRule.WEEKLY,
            reminderTime = LocalDateTime.of(2026, 1, 7, 18, 0)
        )

        assertEquals(
            LocalDateTime.of(2026, 1, 14, 18, 0),
            ReminderScheduler.nextFireTime(reminder, nowWed)
        )
    }

    @Test
    fun weekly_sameDayEarlierTime_rollsForwardToNextWeek() {
        // now is Wednesday 12:00; stored time is Wednesday 09:00.
        val nowWed = LocalDateTime.of(2026, 1, 14, 12, 0)
        val reminder = reminder(
            repeatRule = RepeatRule.WEEKLY,
            reminderTime = LocalDateTime.of(2026, 1, 7, 9, 0)
        )

        assertEquals(
            LocalDateTime.of(2026, 1, 21, 9, 0),
            ReminderScheduler.nextFireTime(reminder, nowWed)
        )
    }

    @Test
    fun monthly_validDay_returnsThisMonthOccurrence() {
        val reminder = reminder(
            repeatRule = RepeatRule.MONTHLY,
            reminderTime = now.minusMonths(2).withDayOfMonth(15).withHour(9).withMinute(0)
        )

        assertEquals(
            now.toLocalDate().withDayOfMonth(15).atTime(9, 0),
            ReminderScheduler.nextFireTime(reminder, now)
        )
    }

    @Test
    fun monthly_pastDayThisMonth_rollsToNextMonth() {
        // now is the 10th; stored day is the 5th (already passed this month).
        val reminder = reminder(
            repeatRule = RepeatRule.MONTHLY,
            reminderTime = now.minusMonths(1).withDayOfMonth(5).withHour(9).withMinute(0)
        )

        assertEquals(
            LocalDateTime.of(2026, 2, 5, 9, 0),
            ReminderScheduler.nextFireTime(reminder, now)
        )
    }

    @Test
    fun monthly_shortMonth_clampsToLastValidDay() {
        // Stored day 31; February 2026 has no 31st, so it must clamp to 28.
        val nowFeb = LocalDateTime.of(2026, 2, 10, 12, 0)
        val reminder = reminder(
            repeatRule = RepeatRule.MONTHLY,
            reminderTime = LocalDateTime.of(2026, 1, 31, 9, 0)
        )

        assertEquals(
            LocalDateTime.of(2026, 2, 28, 9, 0),
            ReminderScheduler.nextFireTime(reminder, nowFeb)
        )
    }

    @Test
    fun monthly_shortMonthSkipWhenThisMonthOccurrenceAlreadyPassed() {
        // Stored day 31, now is February 28 23:00 (clamped occurrence passed).
        val nowFebEnd = LocalDateTime.of(2026, 2, 28, 23, 0)
        val reminder = reminder(
            repeatRule = RepeatRule.MONTHLY,
            reminderTime = LocalDateTime.of(2026, 1, 31, 9, 0)
        )

        assertEquals(
            LocalDateTime.of(2026, 3, 31, 9, 0),
            ReminderScheduler.nextFireTime(reminder, nowFebEnd)
        )
    }

    @Test
    fun inactiveReminder_returnsNull() {
        ReminderStatus.entries.filter { it != ReminderStatus.ACTIVE }.forEach { status ->
            val reminder = reminder(status = status, reminderTime = now.plusHours(1))

            assertNull(ReminderScheduler.nextFireTime(reminder, now))
        }
    }

    @Test
    fun syncPlan_multipleReminders_orderedByTimeThenId() {
        val reminders = listOf(
            reminder("b-later", reminderTime = now.plusHours(2)),
            reminder("a-sooner", reminderTime = now.plusHours(1)),
            reminder("past-once", reminderTime = now.minusHours(1)),
            reminder("completed", status = ReminderStatus.COMPLETED, reminderTime = now.plusHours(3))
        )

        val plan = ReminderScheduler.syncPlan(reminders, now)

        assertEquals(listOf("a-sooner", "b-later"), plan.map { it.reminderId })
        assertEquals(listOf(now.plusHours(1), now.plusHours(2)), plan.map { it.fireTime })
    }

    @Test
    fun syncPlan_deterministicOrderingOnEqualTimes() {
        val reminders = listOf(
            reminder("z-same", reminderTime = now.plusHours(1)),
            reminder("a-same", reminderTime = now.plusHours(1))
        )

        val plan = ReminderScheduler.syncPlan(reminders, now)

        assertEquals(listOf("a-same", "z-same"), plan.map { it.reminderId })
    }

    @Test
    fun syncPlan_recurringMissedReminders_rollForwardNotBackfill() {
        // A daily reminder that was missed for two days schedules only tomorrow.
        val reminder = reminder("daily", repeatRule = RepeatRule.DAILY, reminderTime = now.minusDays(2).withHour(9).withMinute(0))

        val plan = ReminderScheduler.syncPlan(listOf(reminder), now)

        assertEquals(1, plan.size)
        assertEquals(now.toLocalDate().plusDays(1).atTime(9, 0), plan.single().fireTime)
    }

    @Test
    fun syncPlan_empty_returnsEmpty() {
        assertEquals(emptyList<ReminderAlarmSpec>(), ReminderScheduler.syncPlan(emptyList(), now))
    }

    private fun reminder(
        reminderId: String = "rem-1",
        reminderTime: LocalDateTime,
        repeatRule: RepeatRule = RepeatRule.ONCE,
        status: ReminderStatus = ReminderStatus.ACTIVE
    ): ReminderEntity = ReminderEntity(
        reminderId = reminderId,
        title = "Take $reminderId",
        description = null,
        reminderTime = reminderTime,
        repeatRule = repeatRule,
        status = status,
        medicineTag = null,
        patientResponse = PatientResponse.NOT_ASKED,
        addedByCaregiver = false
    )
}
