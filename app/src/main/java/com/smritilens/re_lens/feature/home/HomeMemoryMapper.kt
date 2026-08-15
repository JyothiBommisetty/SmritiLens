package com.smritilens.re_lens.feature.home

import com.smritilens.re_lens.data.local.entity.MemoryEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pure mapping from persisted [MemoryEntity]s to the dashboard's
 * [HomeUiState.MemoryItem]s and positive-memory summary.
 *
 * ## Title derivation
 *
 * `MemoryEntity` has no title column; the existing `MemoryMapper.toDraft`
 * convention reconstructs the title from the summary, so
 * [HomeUiState.MemoryItem.title] is set to [MemoryEntity.summary]. No schema
 * change is involved.
 *
 * ## Dates
 *
 * Same day → "Today", previous day → "Yesterday", otherwise the summary uses
 * the project's `MMMM d` pattern. All inputs are explicit so tests never depend
 * on the system clock.
 *
 * ## Today's memories
 *
 * Filtered by `dateTime.toLocalDate() == today` and sorted newest first
 * (memory id as a deterministic tiebreaker).
 *
 * ## Positive memory
 *
 * The summary of the newest memory with `isPositiveMemory == true`; when none
 * exists the caller-provided neutral fallback is returned — nothing is
 * fabricated.
 */
internal object HomeMemoryMapper {

    fun toMemoryItem(entity: MemoryEntity, today: LocalDate): HomeUiState.MemoryItem =
        HomeUiState.MemoryItem(
            memoryId = entity.memoryId,
            title = entity.summary,
            summary = entity.summary,
            dateText = dateTextFor(entity.dateTime, today),
            keywords = entity.keywords
        )

    fun dateTextFor(dateTime: LocalDateTime, today: LocalDate): String = when (dateTime.toLocalDate()) {
        today -> TEXT_TODAY
        today.minusDays(1) -> TEXT_YESTERDAY
        else -> dateTime.format(DateTimeFormatter.ofPattern(DATE_PATTERN, Locale.getDefault()))
    }

    fun todaysMemories(
        entities: List<MemoryEntity>,
        today: LocalDate
    ): List<HomeUiState.MemoryItem> =
        entities.asSequence()
            .filter { it.dateTime.toLocalDate() == today }
            .sortedWith(
                compareByDescending<MemoryEntity> { it.dateTime }
                    .thenByDescending { it.memoryId }
            )
            .map { toMemoryItem(it, today) }
            .toList()

    fun positiveMemory(entities: List<MemoryEntity>, fallback: String): String =
        newestPositive(entities)?.summary ?: fallback

    /**
     * The id of the newest memory with `isPositiveMemory == true`, or `null`
     * when none exists — used to make the positive-memory card open its detail.
     */
    fun positiveMemoryId(entities: List<MemoryEntity>): String? =
        newestPositive(entities)?.memoryId

    private fun newestPositive(entities: List<MemoryEntity>): MemoryEntity? =
        entities.asSequence()
            .filter { it.isPositiveMemory == true }
            .maxWithOrNull(compareBy<MemoryEntity> { it.dateTime }.thenBy { it.memoryId })

    private const val DATE_PATTERN = "MMMM d"
    private const val TEXT_TODAY = "Today"
    private const val TEXT_YESTERDAY = "Yesterday"
}
