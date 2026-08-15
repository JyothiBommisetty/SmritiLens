package com.smritilens.re_lens.core.reminder

import com.smritilens.re_lens.core.model.RepeatRule
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import java.time.LocalDateTime

/**
 * Creates a reminder from raw manual-entry fields.
 *
 * This is the single write path for the patient-facing "Add reminder" flow. It
 * validates the input, maps it onto a [ReminderEntity] with the same approved
 * persistence defaults the conversation path uses, and persists it through
 * [com.smritilens.re_lens.domain.repository.ReminderRepository] — so the
 * app-lived [ReminderSchedulingCoordinator] picks the new reminder up from its
 * `observeAll` emission and schedules the alarm without any extra plumbing.
 *
 * No Android types are used: the caller supplies [now] explicitly so every
 * result is reproducible and JVM-testable.
 */
interface ReminderCreator {

    /**
     * Validates and persists a reminder.
     *
     * @param title the reminder title (required; trimmed, blank rejected).
     * @param description an optional note; a blank value is stored as `null`.
     * @param scheduledTime the first occurrence; must be strictly after [now].
     * @param repeatRule the recurrence rule (persisted as chosen; the scheduler
     *   already computes recurring fire times).
     * @param now the current time used for the past-time check.
     */
    suspend fun create(
        title: String,
        description: String?,
        scheduledTime: LocalDateTime,
        repeatRule: RepeatRule,
        now: LocalDateTime
    ): ReminderCreateResult
}

/** Outcome of [ReminderCreator.create]. */
sealed interface ReminderCreateResult {

    /** The reminder was validated and persisted. */
    data class Created(val reminder: ReminderEntity) : ReminderCreateResult

    /** The input failed validation; [reason] tells the UI what to correct. */
    data class InvalidInput(val reason: InvalidReason) : ReminderCreateResult

    /** The persistence write failed; the UI shows a fixed safe message. */
    data object Failed : ReminderCreateResult

    enum class InvalidReason {
        /** The title is blank after trimming. */
        BLANK_TITLE,

        /** The scheduled time is not strictly after the current time. */
        PAST_TIME
    }
}
