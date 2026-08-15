package com.smritilens.re_lens.feature.memory

import com.smritilens.re_lens.core.memory.search.MemorySearchResult
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Display-ready memory item backing a [com.smritilens.re_lens.core.ui.components.MemoryCard].
 * Mirrors the home convention (`HomeUiState.MemoryItem`): title is derived from
 * the summary because `MemoryEntity` has no title column. [memoryId] is carried
 * through so a tapped result can open the memory detail screen.
 */
data class MemoryItem(
    val memoryId: String,
    val title: String,
    val summary: String,
    val dateText: String,
    val keywords: List<String>
)

/**
 * Pure mapping from [MemorySearchResult]s to [MemoryItem]s. No Android or
 * Room/database access beyond the [MemoryEntity] already carried by each
 * result. Never reads the system clock: every function takes the current
 * [LocalDate] as an explicit input so it stays deterministic and testable.
 *
 * Mapping follows the existing home convention (`HomeMemoryMapper`):
 *
 * ```
 * title    = memory.summary
 * summary  = memory.summary
 * keywords = memory.keywords
 * dateText = Today | Yesterday | "MMMM d"
 * ```
 *
 * Search ordering is preserved exactly as returned by `MemorySearchEngine`;
 * the mapper never re-ranks.
 */
internal object MemoryResultMapper {

    fun toMemoryItem(result: MemorySearchResult, today: LocalDate): MemoryItem {
        val memory = result.memory
        return MemoryItem(
            memoryId = memory.memoryId,
            title = memory.summary,
            summary = memory.summary,
            dateText = dateTextFor(memory.dateTime, today),
            keywords = memory.keywords
        )
    }

    /**
     * Maps [results] to [MemoryItem]s in input order — the engine's ranked
     * order is preserved and never re-ranked.
     */
    fun toMemoryItems(results: List<MemorySearchResult>, today: LocalDate): List<MemoryItem> =
        results.map { toMemoryItem(it, today) }

    /** `Today` for the same day, `Yesterday` for the previous day, otherwise `MMMM d`. */
    fun dateTextFor(dateTime: LocalDateTime, today: LocalDate): String =
        when (dateTime.toLocalDate()) {
            today -> TEXT_TODAY
            today.minusDays(1) -> TEXT_YESTERDAY
            else -> dateTime.format(DateTimeFormatter.ofPattern(DATE_PATTERN, Locale.getDefault()))
        }

    private const val DATE_PATTERN = "MMMM d"
    private const val TEXT_TODAY = "Today"
    private const val TEXT_YESTERDAY = "Yesterday"
}
