package com.smritilens.re_lens.data.mapper

import com.smritilens.re_lens.core.memory.reminder.ReminderDraft
import com.smritilens.re_lens.core.model.PatientResponse
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.model.RepeatRule
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import java.util.Locale
import java.util.UUID

/**
 * Boundary converter between the domain [ReminderDraft] and the Room
 * [ReminderEntity].
 *
 * The `reminders` table has **no conversationId column** and the schema is not
 * altered, so the draft's fields map onto the entity with the explicitly
 * approved persistence defaults:
 *
 * - [RepeatRule.ONCE] (recurrence calculation is out of scope)
 * - [ReminderStatus.ACTIVE] on creation
 * - [PatientResponse.NOT_ASKED] (no patient interaction yet)
 * - `addedByCaregiver = false` (extracted from a patient conversation)
 * - `medicineTag = null` (v1 does not derive medication names)
 *
 * ## Replay idempotency
 *
 * [reminderId] is derived deterministically from the conversation id, the
 * scheduled time and the normalized title (a name-based UUID). Because
 * [ReminderEntity.reminderId] is the primary key, replaying the same staged
 * artifact after a crash yields the *same* id, so an application-level
 * check-before-insert guard can prevent duplicate reminders without a schema
 * change. See `docs/reminder_extraction.md`.
 */
internal object ReminderMapper {

    fun toEntity(draft: ReminderDraft, conversationId: String): ReminderEntity =
        ReminderEntity(
            reminderId = deriveReminderId(conversationId, draft),
            title = draft.title.trim(),
            description = draft.description,
            reminderTime = draft.scheduledTime,
            repeatRule = RepeatRule.ONCE,
            status = ReminderStatus.ACTIVE,
            medicineTag = null,
            patientResponse = PatientResponse.NOT_ASKED,
            addedByCaregiver = false
        )

    private fun deriveReminderId(conversationId: String, draft: ReminderDraft): String {
        val material = "$conversationId|${draft.scheduledTime}|${draft.title.trim().lowercase(Locale.ROOT)}"
        return UUID.nameUUIDFromBytes(material.toByteArray(Charsets.UTF_8)).toString()
    }
}
