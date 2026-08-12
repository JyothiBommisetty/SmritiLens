package com.smritilens.re_lens.core.memory.reminder

import java.time.LocalDateTime

/**
 * Immutable domain draft of a reminder, produced by a [ReminderEngine] from a
 * conversation transcript.
 *
 * Contains only what the deterministic extractor can resolve (title,
 * optional description, and the scheduled time). The persistence defaults —
 * [com.smritilens.re_lens.core.model.RepeatRule.ONCE],
 * [com.smritilens.re_lens.core.model.ReminderStatus.ACTIVE],
 * [com.smritilens.re_lens.core.model.PatientResponse.NOT_ASKED],
 * `addedByCaregiver = false` and the generated `reminderId` — are applied at
 * the data boundary by
 * [com.smritilens.re_lens.data.mapper.ReminderMapper], never here.
 */
data class ReminderDraft(
    val title: String,
    val description: String?,
    val scheduledTime: LocalDateTime
)
