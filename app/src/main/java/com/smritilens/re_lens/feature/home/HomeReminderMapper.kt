package com.smritilens.re_lens.feature.home

import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import java.time.LocalDateTime

/**
 * Pure selection of the dashboard's next reminder.
 *
 * Only [ReminderStatus.ACTIVE] reminders are candidates. The earliest active
 * reminder at or after [now] wins; if every active reminder has already
 * passed, the earliest active reminder overall is returned; an empty active
 * set returns null. Equal timestamps are broken deterministically by
 * reminderId. Recurring occurrences are not computed yet, so the selector
 * looks at a reminder's base [ReminderEntity.reminderTime].
 */
internal object HomeReminderMapper {

    fun nextReminder(reminders: List<ReminderEntity>, now: LocalDateTime): ReminderEntity? {
        val active = reminders.filter { it.status == ReminderStatus.ACTIVE }
        if (active.isEmpty()) return null
        val candidates = active.filter { !it.reminderTime.isBefore(now) }
            .ifEmpty { active }
        return candidates.minWithOrNull(
            compareBy<ReminderEntity> { it.reminderTime }.thenBy { it.reminderId }
        )
    }
}
