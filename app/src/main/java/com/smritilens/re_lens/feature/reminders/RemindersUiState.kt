package com.smritilens.re_lens.feature.reminders

import com.smritilens.re_lens.core.model.ReminderStatus

/**
 * Display-safe state for the Reminders list. Never exposes entities, exceptions,
 * DAO objects or repository details.
 */
sealed interface RemindersUiState {
    data object Loading : RemindersUiState

    data object Empty : RemindersUiState

    /**
     * @param reminders the reminders to render.
     * @param completingIds ids of reminders whose completion write is in
     *   flight; their action is disabled until the Room flow re-emits.
     * @param completionError a fixed, safe message shown when a completion
     *   write fails; the list itself stays intact.
     * @param deletingIds ids of reminders whose delete write is in flight;
     *   their action is disabled until the Room flow re-emits.
     * @param deletionError a fixed, safe message shown when a delete write
     *   fails; the list itself stays intact.
     */
    data class Ready(
        val reminders: List<ReminderItem>,
        val completingIds: Set<String> = emptySet(),
        val completionError: String? = null,
        val deletingIds: Set<String> = emptySet(),
        val deletionError: String? = null
    ) : RemindersUiState

    data class Error(
        val message: String
    ) : RemindersUiState

    data class ReminderItem(
        val reminderId: String,
        val title: String,
        val timeText: String,
        val status: ReminderStatus
    )
}
