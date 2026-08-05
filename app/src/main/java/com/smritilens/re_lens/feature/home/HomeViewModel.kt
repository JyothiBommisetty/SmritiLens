package com.smritilens.re_lens.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.model.ReminderStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val dateFormatter = DateTimeFormatter.ofPattern(DATE_PATTERN, Locale.getDefault())
    private val timeFormatter = DateTimeFormatter.ofPattern(TIME_PATTERN, Locale.getDefault())

    init {
        viewModelScope.launch {
            while (true) {
                _uiState.value = buildDashboard(LocalDateTime.now())
                delay(CLOCK_TICK_MS)
            }
        }
    }

    private fun buildDashboard(now: LocalDateTime): HomeUiState.Dashboard =
        HomeUiState.Dashboard(
            greeting = greetingFor(now),
            currentDay = now.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
            currentDate = now.format(dateFormatter),
            currentTime = now.format(timeFormatter),
            positiveMemory = SAMPLE_POSITIVE_MEMORY,
            nextReminder = SAMPLE_NEXT_REMINDER,
            todaysMemories = SAMPLE_TODAYS_MEMORIES
        )

    private fun greetingFor(now: LocalDateTime): String = when (now.hour) {
        in 0 until 12 -> "Good Morning"
        in 12 until 17 -> "Good Afternoon"
        else -> "Good Evening"
    }

    private companion object {
        const val CLOCK_TICK_MS = 60_000L

        const val DATE_PATTERN = "MMMM d"
        const val TIME_PATTERN = "h:mm a"

        const val SAMPLE_POSITIVE_MEMORY = "You spoke with Sarah yesterday."

        val SAMPLE_NEXT_REMINDER = HomeUiState.ReminderItem(
            title = "Lisinopril",
            timeText = "6:30 PM",
            status = ReminderStatus.ACTIVE
        )

        val SAMPLE_TODAYS_MEMORIES = listOf(
            HomeUiState.MemoryItem(
                title = "Morning coffee",
                summary = "A quiet cup of coffee with Rajesh on the balcony.",
                dateText = "Today",
                keywords = listOf("coffee", "balcony")
            ),
            HomeUiState.MemoryItem(
                title = "Garden walk",
                summary = "A slow walk in the garden, feeling the warm sun.",
                dateText = "Today",
                keywords = listOf("garden", "walk")
            )
        )
    }
}
