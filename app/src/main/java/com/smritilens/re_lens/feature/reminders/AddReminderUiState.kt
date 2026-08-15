package com.smritilens.re_lens.feature.reminders

import com.smritilens.re_lens.core.model.RepeatRule
import java.time.LocalDate
import java.time.LocalTime

/**
 * Display-safe state for the "Add reminder" form. Never exposes entities,
 * exceptions, DAO objects or repository details.
 *
 * @param title required reminder title (blank rejected on submit).
 * @param description optional note.
 * @param date the first-occurrence date.
 * @param time the first-occurrence time (24 h internally; rendered as `h:mm a`).
 * @param repeatRule the recurrence rule persisted as chosen.
 * @param isSubmitted true once the user pressed Save, so field errors appear.
 * @param isSaving true while the persistence write is in flight.
 * @param saved true once the reminder was created successfully.
 * @param errorMessage a fixed, safe message for past-time or persistence errors.
 */
data class AddReminderUiState(
    val title: String = "",
    val description: String = "",
    val date: LocalDate = LocalDate.now(),
    val time: LocalTime = LocalTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0),
    val repeatRule: RepeatRule = RepeatRule.ONCE,
    val isSubmitted: Boolean = false,
    val isSaving: Boolean = false,
    val saved: Boolean = false,
    val errorMessage: String? = null
) {
    val titleError: Boolean get() = isSubmitted && title.isBlank()

    val isFormValid: Boolean get() = title.isNotBlank()
}
