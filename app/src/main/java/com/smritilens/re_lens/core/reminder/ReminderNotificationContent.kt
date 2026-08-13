package com.smritilens.re_lens.core.reminder

import com.smritilens.re_lens.data.local.entity.ReminderEntity

/**
 * Fully deterministic, UI-safe content of one reminder notification.
 *
 * @param channelId   stable Android notification channel identifier.
 * @param channelName human-readable channel name shown in system settings.
 * @param title       notification title (never blank).
 * @param body        notification text; may be empty but never contains a
 *   dangling blank line.
 */
data class ReminderNotificationData(
    val channelId: String,
    val channelName: String,
    val title: String,
    val body: String
)

/**
 * Pure mapping from a persisted [ReminderEntity] to notification content.
 *
 * No Android types are used, so the mapping is JVM-testable. Rules:
 *
 * - The title is the reminder's own title, trimmed; a blank title falls back
 *   to [DEFAULT_TITLE].
 * - The body includes the medicine name when [ReminderEntity.medicineTag] is
 *   non-blank, prefixed with `"Medicine: "`.
 * - The body includes [ReminderEntity.description] only when it is non-blank.
 * - Each body line appears at most once; a blank description produces no
 *   empty line.
 * - Only the medicine name is surfaced; no other sensitive data is exposed.
 */
object ReminderNotificationContent {

    const val CHANNEL_ID = "reminder_notifications"

    const val CHANNEL_NAME = "Reminders"

    const val DEFAULT_TITLE = "Reminder"

    fun content(reminder: ReminderEntity): ReminderNotificationData =
        ReminderNotificationData(
            channelId = CHANNEL_ID,
            channelName = CHANNEL_NAME,
            title = title(reminder),
            body = body(reminder)
        )

    fun title(reminder: ReminderEntity): String =
        reminder.title.trim().ifBlank { DEFAULT_TITLE }

    fun body(reminder: ReminderEntity): String {
        val lines = buildList {
            reminder.medicineTag?.trim()?.takeIf { it.isNotBlank() }?.let { tag ->
                add("Medicine: $tag")
            }
            reminder.description?.trim()?.takeIf { it.isNotBlank() }?.let { description ->
                add(description)
            }
        }
        return lines.joinToString("\n")
    }
}
