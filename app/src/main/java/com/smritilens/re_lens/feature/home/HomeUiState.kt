package com.smritilens.re_lens.feature.home

import com.smritilens.re_lens.core.model.ReminderStatus

sealed interface HomeUiState {
    data object Loading : HomeUiState

    data class Error(val message: String) : HomeUiState

    data class Dashboard(
        val greeting: String,
        val currentDay: String,
        val currentDate: String,
        val currentTime: String,
        val positiveMemory: String,
        val positiveMemoryId: String?,
        val nextReminder: ReminderItem?,
        val todaysMemories: List<MemoryItem>
    ) : HomeUiState

    data class ReminderItem(
        val title: String,
        val timeText: String,
        val status: ReminderStatus
    )

    data class MemoryItem(
        val memoryId: String,
        val title: String,
        val summary: String,
        val dateText: String,
        val keywords: List<String>
    )
}
