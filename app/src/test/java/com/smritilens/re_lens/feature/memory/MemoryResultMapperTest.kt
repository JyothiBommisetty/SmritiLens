package com.smritilens.re_lens.feature.memory

import com.smritilens.re_lens.core.memory.search.MemoryMatchReason
import com.smritilens.re_lens.core.memory.search.MemorySearchResult
import com.smritilens.re_lens.core.model.SourceType
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Pure-JVM tests for [MemoryResultMapper]. All dates are fixed values; the
 * mapper never reads the system clock, and the "older / future date"
 * assertions derive their expected strings from the same locale-aware
 * `MMMM d` pattern so they are deterministic under any default locale
 * (mirrors `HomeMemoryMapperTest`).
 */
class MemoryResultMapperTest {

    private val today = LocalDate.of(2026, 1, 10)

    @Test
    fun summaryBecomesTitle() {
        val item = MemoryResultMapper.toMemoryItem(
            result(memory("mem-1", summary = "Morning coffee")),
            today
        )

        assertEquals("Morning coffee", item.title)
    }

    @Test
    fun memoryIdIsPreserved() {
        val item = MemoryResultMapper.toMemoryItem(
            result(memory("mem-42", summary = "Morning coffee")),
            today
        )

        assertEquals("mem-42", item.memoryId)
    }

    @Test
    fun summaryRemainsSummary() {
        val item = MemoryResultMapper.toMemoryItem(
            result(memory("mem-1", summary = "A walk in the garden")),
            today
        )

        assertEquals("A walk in the garden", item.summary)
    }

    @Test
    fun keywordsArePreserved() {
        val keywords = listOf("garden", "walk", "sun")
        val item = MemoryResultMapper.toMemoryItem(
            result(memory("mem-1", keywords = keywords)),
            today
        )

        assertEquals(keywords, item.keywords)
    }

    @Test
    fun sameDayDateTextIsToday() {
        val dateTime = today.atTime(7, 30)

        assertEquals("Today", MemoryResultMapper.dateTextFor(dateTime, today))
    }

    @Test
    fun previousDayDateTextIsYesterday() {
        val dateTime = today.minusDays(1).atTime(18, 45)

        assertEquals("Yesterday", MemoryResultMapper.dateTextFor(dateTime, today))
    }

    @Test
    fun olderDateUsesMonthDayPattern() {
        val dateTime = LocalDateTime.of(2025, 12, 25, 9, 15)
        val expected = DateTimeFormatter.ofPattern("MMMM d", Locale.getDefault()).format(dateTime)

        assertEquals(expected, MemoryResultMapper.dateTextFor(dateTime, today))
        assertNotEquals("Today", MemoryResultMapper.dateTextFor(dateTime, today))
        assertNotEquals("Yesterday", MemoryResultMapper.dateTextFor(dateTime, today))
    }

    @Test
    fun futureDateIsDeterministic() {
        val dateTime = LocalDateTime.of(2026, 3, 1, 9, 15)
        val expected = DateTimeFormatter.ofPattern("MMMM d", Locale.getDefault()).format(dateTime)

        assertEquals(expected, MemoryResultMapper.dateTextFor(dateTime, today))
    }

    @Test
    fun multipleResultsPreserveInputOrder() {
        val results = listOf(
            result(memory("first", summary = "First memory")),
            result(memory("second", summary = "Second memory")),
            result(memory("third", summary = "Third memory"))
        )

        val items = MemoryResultMapper.toMemoryItems(results, today)

        assertEquals(
            listOf("First memory", "Second memory", "Third memory"),
            items.map { it.summary }
        )
    }

    private fun memory(
        memoryId: String,
        dateTime: LocalDateTime = today.atTime(10, 0),
        summary: String = "summary-$memoryId",
        keywords: List<String> = listOf("keyword-$memoryId")
    ): MemoryEntity = MemoryEntity(
        memoryId = memoryId,
        personId = null,
        summary = summary,
        keywords = keywords,
        dateTime = dateTime,
        location = null,
        importanceScore = 0.5f,
        sourceType = SourceType.CONVERSATION,
        isPendingReview = true,
        isPositiveMemory = null
    )

    private fun result(memory: MemoryEntity): MemorySearchResult = MemorySearchResult(
        memory = memory,
        matchReason = MemoryMatchReason.UNRESTRICTED,
        relevanceScore = 0f,
        matchedKeywords = emptyList()
    )
}
