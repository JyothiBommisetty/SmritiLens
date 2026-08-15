package com.smritilens.re_lens.feature.memory

import com.smritilens.re_lens.core.model.SourceType
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Display-ready item backing the memory detail screen. Mirrors the card
 * conventions ([HomeMemoryMapper], [MemoryResultMapper]): the title is derived
 * from the summary because `MemoryEntity` has no title column.
 *
 * @property personText the resolved person's name, or [MemoryDetailMapper.UNKNOWN_PERSON_TEXT]
 *   when the memory has no person or the person can no longer be resolved.
 * @property importanceText a percentage string when [MemoryEntity.importanceScore]
 *   is present, otherwise `null`.
 * @property isPositiveMemory the persisted positive flag (`null` when unknown).
 * @property isPendingReview the persisted pending-review flag.
 */
data class MemoryDetailItem(
    val memoryId: String,
    val title: String,
    val summary: String,
    val dateText: String,
    val timeText: String,
    val keywords: List<String>,
    val personText: String,
    val sourceText: String,
    val locationText: String?,
    val importanceText: String?,
    val isPositiveMemory: Boolean?,
    val isPendingReview: Boolean
)

/**
 * Pure mapping from a persisted [MemoryEntity] plus an optionally resolved
 * person name to a [MemoryDetailItem]. No Android or Room access and never
 * reads the system clock: the current [LocalDate] is an explicit input so the
 * mapping stays deterministic and testable.
 *
 * Formatting follows the existing conventions ([HomeMemoryMapper],
 * [MemoryResultMapper]): dates render as `Today` / `Yesterday` / `MMMM d`,
 * and the time uses the dashboard's `h:mm a` pattern.
 */
internal object MemoryDetailMapper {

    fun toDetailItem(
        memory: MemoryEntity,
        personName: String?,
        today: LocalDate
    ): MemoryDetailItem =
        MemoryDetailItem(
            memoryId = memory.memoryId,
            title = memory.summary,
            summary = memory.summary,
            dateText = dateTextFor(memory.dateTime, today),
            timeText = timeTextFor(memory.dateTime),
            keywords = memory.keywords,
            personText = personName ?: UNKNOWN_PERSON_TEXT,
            sourceText = sourceLabel(memory.sourceType),
            locationText = memory.location?.takeIf { it.isNotBlank() },
            importanceText = importanceLabel(memory.importanceScore),
            isPositiveMemory = memory.isPositiveMemory,
            isPendingReview = memory.isPendingReview
        )

    /** `Today` for the same day, `Yesterday` for the previous day, otherwise `MMMM d`. */
    fun dateTextFor(dateTime: LocalDateTime, today: LocalDate): String =
        when (dateTime.toLocalDate()) {
            today -> TEXT_TODAY
            today.minusDays(1) -> TEXT_YESTERDAY
            else -> dateTime.format(DateTimeFormatter.ofPattern(DATE_PATTERN, Locale.getDefault()))
        }

    /** Time using the dashboard's `h:mm a` pattern. */
    fun timeTextFor(dateTime: LocalDateTime): String =
        dateTime.format(DateTimeFormatter.ofPattern(TIME_PATTERN, Locale.getDefault()))

    fun sourceLabel(source: SourceType): String = when (source) {
        SourceType.CAMERA -> "Camera"
        SourceType.CONVERSATION -> "Conversation"
        SourceType.MANUAL -> "Manual"
        SourceType.IMPORTED -> "Imported"
    }

    /** Renders the persisted `0f..1f` score as a rounded percentage, or `null` when absent. */
    fun importanceLabel(score: Float?): String? =
        score?.let { "${(it * 100).roundToInt()}%" }

    const val UNKNOWN_PERSON_TEXT = "Unknown"

    private const val DATE_PATTERN = "MMMM d"
    private const val TIME_PATTERN = "h:mm a"
    private const val TEXT_TODAY = "Today"
    private const val TEXT_YESTERDAY = "Yesterday"
}
