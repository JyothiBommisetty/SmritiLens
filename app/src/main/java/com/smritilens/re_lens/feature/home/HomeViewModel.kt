package com.smritilens.re_lens.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import com.smritilens.re_lens.domain.repository.MemoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch

/**
 * Builds the dashboard from two live inputs: a 60-second clock and the persisted
 * [MemoryEntity]s observed via [MemoryRepository]. The dashboard is rebuilt on
 * every clock tick and on every Room change, so a memory saved after a
 * conversation appears under "Today's memories" without a manual refresh.
 *
 * Reminders are not Room-backed yet, so the next-reminder card keeps its
 * placeholder item; only the memory sections are driven by real data.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val dateFormatter = DateTimeFormatter.ofPattern(DATE_PATTERN, Locale.getDefault())
    private val timeFormatter = DateTimeFormatter.ofPattern(TIME_PATTERN, Locale.getDefault())

    init {
        viewModelScope.launch {
            combine(memoryRepository.observeAll(), clockTicker()) { memories, _ -> memories }
                .collect { memories ->
                    _uiState.value = buildDashboard(LocalDateTime.now(), memories)
                }
        }
    }

    /** Emits immediately, then every [CLOCK_TICK_MS]; drives the clock fields. */
    private fun clockTicker(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(CLOCK_TICK_MS)
        }
    }

    private fun buildDashboard(
        now: LocalDateTime,
        memories: List<MemoryEntity>
    ): HomeUiState.Dashboard =
        HomeUiState.Dashboard(
            greeting = greetingFor(now),
            currentDay = now.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()),
            currentDate = now.format(dateFormatter),
            currentTime = now.format(timeFormatter),
            positiveMemory = HomeMemoryMapper.positiveMemory(memories, FALLBACK_POSITIVE_MEMORY),
            nextReminder = SAMPLE_NEXT_REMINDER,
            todaysMemories = HomeMemoryMapper.todaysMemories(memories, now.toLocalDate())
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

        const val FALLBACK_POSITIVE_MEMORY = "No positive memory to share yet."

        val SAMPLE_NEXT_REMINDER = HomeUiState.ReminderItem(
            title = "Lisinopril",
            timeText = "6:30 PM",
            status = ReminderStatus.ACTIVE
        )
    }
}
