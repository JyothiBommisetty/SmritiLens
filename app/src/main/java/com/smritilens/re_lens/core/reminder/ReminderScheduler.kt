package com.smritilens.re_lens.core.reminder

import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.model.RepeatRule
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth

/**
 * A single reminder's next intended alarm.
 *
 * @param reminderId identity of the [ReminderEntity] this spec belongs to.
 * @param fireTime   the exact point in time the alarm should fire; always
 *   strictly after the `now` used to compute the plan.
 */
data class ReminderAlarmSpec(
    val reminderId: String,
    val fireTime: LocalDateTime
)

/**
 * Pure, deterministic computation of *when* a reminder should next fire.
 *
 * This object has no Android types: callers supply the reminder and an
 * explicit [now], so every result is reproducible and JVM-testable. It only
 * answers the question "when"; scheduling the actual alarm and posting the
 * notification are handled by the Android layer.
 *
 * ## Ground rules
 *
 * - Only [ReminderStatus.ACTIVE] reminders can produce a fire time; any other
 *   status yields `null`.
 * - A fire time is **never** in the past or at `now`: occurrences are strictly
 *   after the supplied `now`.
 * - A reminder whose base [ReminderEntity.reminderTime] is still in the future
 *   always fires at exactly that time first (its first occurrence).
 * - Missed one-time reminders do **not** catch up: once
 *   [ReminderEntity.reminderTime] has passed, a [RepeatRule.ONCE] reminder is
 *   done and returns `null`. There is no burst of historical notifications
 *   after boot or process death.
 *
 * ## Recurrence semantics
 *
 * - [RepeatRule.ONCE]: the base [ReminderEntity.reminderTime] when it is
 *   strictly after `now`; otherwise `null`.
 * - [RepeatRule.DAILY]: "every day at the stored time of day". Today's
 *   occurrence when it is strictly after `now`, otherwise tomorrow's
 *   occurrence. A future base time still returns the base time first.
 * - [RepeatRule.WEEKLY]: "every week on the stored weekday at the stored time
 *   of day". The next date strictly after `now` that falls on the stored
 *   weekday, at the stored time.
 * - [RepeatRule.MONTHLY]: "every month on the stored day of month at the
 *   stored time of day". Shorter months clamp the day to their last valid day
 *   (for example a 31st in February becomes the 28th or 29th). The next
 *   occurrence strictly after `now` is returned, never a past one.
 *
 * These semantics intentionally mirror the fields already present on
 * [ReminderEntity]/[RepeatRule]; no recurrence vocabulary is invented.
 */
object ReminderScheduler {

    /**
     * Returns the next fire time for [reminder] strictly after [now], or
     * `null` when the reminder should no longer fire (non-ACTIVE status, or an
     * already-passed one-time reminder).
     */
    fun nextFireTime(reminder: ReminderEntity, now: LocalDateTime): LocalDateTime? {
        if (reminder.status != ReminderStatus.ACTIVE) return null
        if (reminder.reminderTime.isAfter(now)) return reminder.reminderTime
        return when (reminder.repeatRule) {
            RepeatRule.ONCE -> null
            RepeatRule.DAILY -> dailyOccurrence(reminder, now)
            RepeatRule.WEEKLY -> weeklyOccurrence(reminder, now)
            RepeatRule.MONTHLY -> monthlyOccurrence(reminder, now)
        }
    }

    /**
     * Computes the alarm plan for a whole list of reminders: one spec per
     * ACTIVE reminder that still has a future occurrence, ordered
     * deterministically by fire time and then by reminder id. Reminders that
     * must not fire any more are simply absent (the caller cancels any
     * previously scheduled alarm for them).
     */
    fun syncPlan(reminders: List<ReminderEntity>, now: LocalDateTime): List<ReminderAlarmSpec> =
        reminders
            .mapNotNull { reminder ->
                nextFireTime(reminder, now)?.let { fireTime ->
                    ReminderAlarmSpec(reminder.reminderId, fireTime)
                }
            }
            .sortedWith(compareBy<ReminderAlarmSpec> { it.fireTime }.thenBy { it.reminderId })

    private fun dailyOccurrence(reminder: ReminderEntity, now: LocalDateTime): LocalDateTime {
        val candidate = now.toLocalDate().atTime(reminder.reminderTime.toLocalTime())
        return if (candidate.isAfter(now)) candidate else candidate.plusDays(1)
    }

    private fun weeklyOccurrence(reminder: ReminderEntity, now: LocalDateTime): LocalDateTime {
        val storedDay = reminder.reminderTime.dayOfWeek
        var candidate = now.toLocalDate().atTime(reminder.reminderTime.toLocalTime())
        if (!candidate.isAfter(now)) {
            candidate = candidate.plusDays(1)
        }
        while (candidate.dayOfWeek != storedDay) {
            candidate = candidate.plusDays(1)
        }
        return candidate
    }

    private fun monthlyOccurrence(reminder: ReminderEntity, now: LocalDateTime): LocalDateTime {
        val storedDay = reminder.reminderTime.dayOfMonth
        val time = reminder.reminderTime.toLocalTime()
        var candidate = occurrence(now.year, now.monthValue, storedDay, time)
        if (!candidate.isAfter(now)) {
            val nextMonth = YearMonth.of(now.year, now.monthValue).plusMonths(1)
            candidate = occurrence(nextMonth.year, nextMonth.monthValue, storedDay, time)
        }
        return candidate
    }

    private fun occurrence(year: Int, month: Int, storedDay: Int, time: LocalTime): LocalDateTime {
        val lastValidDay = YearMonth.of(year, month).lengthOfMonth()
        return LocalDateTime.of(LocalDate.of(year, month, minOf(storedDay, lastValidDay)), time)
    }
}
