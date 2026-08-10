package com.smritilens.re_lens.feature.reminders

import com.smritilens.re_lens.data.local.entity.ReminderEntity
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure mapping from persisted [ReminderEntity]s to the screen's
 * [RemindersUiState.ReminderItem]. Only the fields the list UI needs are
 * exposed; optional fields such as [ReminderEntity.medicineTag] and
 * [ReminderEntity.description] are intentionally omitted because the
 * [ReminderCard][com.smritilens.re_lens.core.ui.components.ReminderCard] does
 * not render them.
 */
internal object RemindersMapper {

    fun toItem(entity: ReminderEntity): RemindersUiState.ReminderItem =
        RemindersUiState.ReminderItem(
            reminderId = entity.reminderId,
            title = entity.title,
            timeText = entity.reminderTime.format(
                DateTimeFormatter.ofPattern(TIME_PATTERN, Locale.getDefault())
            ),
            status = entity.status
        )

    private const val TIME_PATTERN = "h:mm a"
}
