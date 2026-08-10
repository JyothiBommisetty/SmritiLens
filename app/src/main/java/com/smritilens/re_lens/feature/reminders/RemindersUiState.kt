package com.smritilens.re_lens.feature.reminders

import com.smritilens.re_lens.core.model.ReminderStatus

sealed interface RemindersUiState {
    data object Loading : RemindersUiState

    data object Empty : RemindersUiState

    data class Ready(
        val reminders: List<ReminderItem>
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
