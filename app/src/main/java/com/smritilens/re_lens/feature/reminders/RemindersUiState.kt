package com.smritilens.re_lens.feature.reminders

sealed interface RemindersUiState {
    data object Ready : RemindersUiState
}
