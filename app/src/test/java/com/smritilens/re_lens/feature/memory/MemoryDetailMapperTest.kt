package com.smritilens.re_lens.feature.memory

import com.smritilens.re_lens.core.model.SourceType
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Pure-JVM tests for [MemoryDetailMapper]. All dates are fixed values; the
 * mapper never reads the system clock, and expected strings for the
 * locale-aware `MMMM d` / `h:mm a` patterns are derived from the same formatter
 * so assertions are deterministic under any default locale (mirrors
 * `HomeMemoryMapperTest` / `MemoryResultMapperTest`).
 */
class MemoryDetailMapperTest {

    private val today = LocalDate.of(2026, 1, 10)

    @Test
    fun completeEntityMapsAllFields() {
        val dateTime = LocalDateTime.of(2026, 1, 8, 14, 30)
        val entity = MemoryEntity(
            memoryId = "mem-9",
            personId = "person-1",
            summary = "Birthday lunch at the coast",
            keywords = listOf("birthday", "coast"),
            dateTime = dateTime,
            location = "Seaside Cafe",
            importanceScore = 0.75f,
            sourceType = SourceType.CONVERSATION,
            isPendingReview = false,
            isPositiveMemory = true
        )

        val item = MemoryDetailMapper.toDetailItem(entity, personName = "Anna", today = today)

        assertEquals("mem-9", item.memoryId)
        assertEquals("Birthday lunch at the coast", item.title)
        assertEquals("Birthday lunch at the coast", item.summary)
        assertEquals(listOf("birthday", "coast"), item.keywords)
        val expectedDate = DateTimeFormatter.ofPattern("MMMM d", Locale.getDefault()).format(dateTime)
        assertEquals(expectedDate, item.dateText)
        assertEquals(expectedTime(dateTime), item.timeText)
        assertEquals("Anna", item.personText)
        assertEquals("Conversation", item.sourceText)
        assertEquals("Seaside Cafe", item.locationText)
        assertEquals("75%", item.importanceText)
        assertEquals(true, item.isPositiveMemory)
        assertEquals(false, item.isPendingReview)
    }

    @Test
    fun titleDerivesFromSummary() {
        val item = MemoryDetailMapper.toDetailItem(
            memory(dateTime = today.atTime(10, 0), summary = "A walk in the garden"),
            personName = null,
            today = today
        )

        assertEquals("A walk in the garden", item.title)
        assertEquals("A walk in the garden", item.summary)
    }

    @Test
    fun keywordsPassThroughUnchanged() {
        val keywords = listOf("garden", "walk", "sun")
        val item = MemoryDetailMapper.toDetailItem(
            memory(dateTime = today.atTime(10, 0), keywords = keywords),
            personName = null,
            today = today
        )

        assertEquals(keywords, item.keywords)
    }

    @Test
    fun sameDayDateIsToday() {
        val item = MemoryDetailMapper.toDetailItem(
            memory(dateTime = today.atTime(7, 30)),
            personName = null,
            today = today
        )

        assertEquals("Today", item.dateText)
    }

    @Test
    fun previousDayDateIsYesterday() {
        val item = MemoryDetailMapper.toDetailItem(
            memory(dateTime = today.minusDays(1).atTime(18, 45)),
            personName = null,
            today = today
        )

        assertEquals("Yesterday", item.dateText)
    }

    @Test
    fun olderDateUsesMonthDayPattern() {
        val dateTime = LocalDateTime.of(2025, 12, 25, 9, 15)
        val item = MemoryDetailMapper.toDetailItem(
            memory(dateTime = dateTime),
            personName = null,
            today = today
        )

        val expected = DateTimeFormatter.ofPattern("MMMM d", Locale.getDefault()).format(dateTime)
        assertEquals(expected, item.dateText)
    }

    @Test
    fun timeUsesDashboardPattern() {
        val dateTime = LocalDateTime.of(2026, 1, 8, 14, 30)
        val item = MemoryDetailMapper.toDetailItem(
            memory(dateTime = dateTime),
            personName = null,
            today = today
        )

        assertEquals(expectedTime(dateTime), item.timeText)
    }

    @Test
    fun sourceLabelsCoverAllTypes() {
        assertEquals("Camera", MemoryDetailMapper.sourceLabel(SourceType.CAMERA))
        assertEquals("Conversation", MemoryDetailMapper.sourceLabel(SourceType.CONVERSATION))
        assertEquals("Manual", MemoryDetailMapper.sourceLabel(SourceType.MANUAL))
        assertEquals("Imported", MemoryDetailMapper.sourceLabel(SourceType.IMPORTED))
    }

    @Test
    fun importanceRendersAsRoundedPercentage() {
        assertEquals("0%", MemoryDetailMapper.importanceLabel(0f))
        assertEquals("50%", MemoryDetailMapper.importanceLabel(0.5f))
        assertEquals("100%", MemoryDetailMapper.importanceLabel(1f))
        assertEquals("43%", MemoryDetailMapper.importanceLabel(0.432f))
    }

    @Test
    fun nullImportanceRendersNull() {
        val item = MemoryDetailMapper.toDetailItem(
            memory(dateTime = today.atTime(10, 0), importanceScore = null),
            personName = null,
            today = today
        )

        assertNull(item.importanceText)
    }

    @Test
    fun positiveFlagPassesThrough() {
        assertEquals(
            true,
            MemoryDetailMapper.toDetailItem(
                memory(dateTime = today.atTime(10, 0), isPositiveMemory = true),
                personName = null,
                today = today
            ).isPositiveMemory
        )
        assertEquals(
            null,
            MemoryDetailMapper.toDetailItem(
                memory(dateTime = today.atTime(10, 0), isPositiveMemory = null),
                personName = null,
                today = today
            ).isPositiveMemory
        )
    }

    @Test
    fun pendingReviewPassesThrough() {
        assertEquals(
            true,
            MemoryDetailMapper.toDetailItem(
                memory(dateTime = today.atTime(10, 0), isPendingReview = true),
                personName = null,
                today = today
            ).isPendingReview
        )
        assertEquals(
            false,
            MemoryDetailMapper.toDetailItem(
                memory(dateTime = today.atTime(10, 0), isPendingReview = false),
                personName = null,
                today = today
            ).isPendingReview
        )
    }

    @Test
    fun resolvedPersonNameIsUsed() {
        val item = MemoryDetailMapper.toDetailItem(
            memory(dateTime = today.atTime(10, 0)),
            personName = "Anna",
            today = today
        )

        assertEquals("Anna", item.personText)
    }

    @Test
    fun nullPersonFallsBackToUnknown() {
        val item = MemoryDetailMapper.toDetailItem(
            memory(dateTime = today.atTime(10, 0)),
            personName = null,
            today = today
        )

        assertEquals(MemoryDetailMapper.UNKNOWN_PERSON_TEXT, item.personText)
    }

    @Test
    fun blankLocationIsNotExposed() {
        val item = MemoryDetailMapper.toDetailItem(
            memory(dateTime = today.atTime(10, 0), location = "   "),
            personName = null,
            today = today
        )

        assertNull(item.locationText)
    }

    @Test
    fun presentLocationIsExposed() {
        val item = MemoryDetailMapper.toDetailItem(
            memory(dateTime = today.atTime(10, 0), location = "Home"),
            personName = null,
            today = today
        )

        assertEquals("Home", item.locationText)
    }

    private fun memory(
        dateTime: LocalDateTime,
        summary: String = "summary",
        keywords: List<String> = listOf("keyword"),
        location: String? = null,
        importanceScore: Float? = 0.5f,
        sourceType: SourceType = SourceType.CONVERSATION,
        isPendingReview: Boolean = true,
        isPositiveMemory: Boolean? = null
    ): MemoryEntity = MemoryEntity(
        memoryId = "mem-1",
        personId = "person-1",
        summary = summary,
        keywords = keywords,
        dateTime = dateTime,
        location = location,
        importanceScore = importanceScore,
        sourceType = sourceType,
        isPendingReview = isPendingReview,
        isPositiveMemory = isPositiveMemory
    )

    private fun expectedTime(dateTime: LocalDateTime): String =
        DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()).format(dateTime)
}
