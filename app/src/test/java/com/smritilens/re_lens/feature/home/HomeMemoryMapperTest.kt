package com.smritilens.re_lens.feature.home

import com.smritilens.re_lens.core.model.SourceType
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [HomeMemoryMapper]. All dates are fixed values; the
 * mapper never reads the system clock, and the "older date" assertion derives
 * its expected string from the same locale-aware `MMMM d` pattern so it is
 * deterministic under any default locale.
 */
class HomeMemoryMapperTest {

    private val today = LocalDate.of(2026, 1, 10)

    @Test
    fun memoryEntityMapsToMemoryItem() {
        val entity = memory(
            memoryId = "mem-1",
            dateTime = today.atTime(10, 0),
            summary = "Morning coffee",
            keywords = listOf("coffee", "balcony")
        )

        val item = HomeMemoryMapper.toMemoryItem(entity, today)

        assertEquals("mem-1", item.memoryId)
        assertEquals("Morning coffee", item.summary)
        assertEquals(listOf("coffee", "balcony"), item.keywords)
        assertEquals("Today", item.dateText)
    }

    @Test
    fun titleDerivesFromSummary() {
        val entity = memory(
            memoryId = "mem-1",
            dateTime = today.atTime(10, 0),
            summary = "A walk in the garden"
        )

        val item = HomeMemoryMapper.toMemoryItem(entity, today)

        assertEquals("A walk in the garden", item.title)
    }

    @Test
    fun keywordsPassThroughUnchanged() {
        val entity = memory(
            memoryId = "mem-1",
            dateTime = today.atTime(10, 0),
            keywords = listOf("garden", "walk", "sun")
        )

        val item = HomeMemoryMapper.toMemoryItem(entity, today)

        assertEquals(listOf("garden", "walk", "sun"), item.keywords)
    }

    @Test
    fun sameDayDateTextIsToday() {
        val dateTime = today.atTime(7, 30)

        assertEquals("Today", HomeMemoryMapper.dateTextFor(dateTime, today))
    }

    @Test
    fun previousDayDateTextIsYesterday() {
        val dateTime = today.minusDays(1).atTime(18, 45)

        assertEquals("Yesterday", HomeMemoryMapper.dateTextFor(dateTime, today))
    }

    @Test
    fun olderDateUsesMonthDayPattern() {
        val dateTime = LocalDateTime.of(2026, 1, 5, 9, 15)
        val expected = DateTimeFormatter.ofPattern("MMMM d", Locale.getDefault()).format(dateTime)

        assertEquals(expected, HomeMemoryMapper.dateTextFor(dateTime, today))
        assertTrue(HomeMemoryMapper.dateTextFor(dateTime, today) != "Today")
        assertTrue(HomeMemoryMapper.dateTextFor(dateTime, today) != "Yesterday")
    }

    @Test
    fun todaysMemoriesFilterToTodayOnly() {
        val entities = listOf(
            memory("older", today.minusDays(2).atTime(10, 0)),
            memory("today-1", today.atTime(9, 0)),
            memory("yesterday", today.minusDays(1).atTime(10, 0)),
            memory("today-2", today.atTime(11, 0))
        )

        val items = HomeMemoryMapper.todaysMemories(entities, today)

        assertEquals(listOf("summary-today-2", "summary-today-1"), items.map { it.summary })
    }

    @Test
    fun todaysMemoriesSortedNewestFirst() {
        val entities = listOf(
            memory("early", today.atTime(8, 0), summary = "Early"),
            memory("late", today.atTime(14, 30), summary = "Late"),
            memory("noon", today.atTime(12, 0), summary = "Noon")
        )

        val items = HomeMemoryMapper.todaysMemories(entities, today)

        assertEquals(listOf("Late", "Noon", "Early"), items.map { it.summary })
    }

    @Test
    fun positiveMemorySelectsNewestPositive() {
        val entities = listOf(
            memory("older-positive", today.minusDays(1).atTime(10, 0), summary = "Older", isPositiveMemory = true),
            memory("non-positive", today.atTime(9, 0), summary = "Neutral"),
            memory("newer-positive", today.atTime(11, 0), summary = "Newest", isPositiveMemory = true)
        )

        assertEquals("Newest", HomeMemoryMapper.positiveMemory(entities, "fallback"))
    }

    @Test
    fun noPositiveMemoryReturnsFallback() {
        val entities = listOf(
            memory("a", today.atTime(9, 0), summary = "A", isPositiveMemory = null),
            memory("b", today.atTime(10, 0), summary = "B", isPositiveMemory = false)
        )

        assertEquals("fallback", HomeMemoryMapper.positiveMemory(entities, "fallback"))
    }

    @Test
    fun positiveMemoryIdSelectsNewestPositive() {
        val entities = listOf(
            memory("older-positive", today.minusDays(1).atTime(10, 0), summary = "Older", isPositiveMemory = true),
            memory("non-positive", today.atTime(9, 0), summary = "Neutral"),
            memory("newer-positive", today.atTime(11, 0), summary = "Newest", isPositiveMemory = true)
        )

        assertEquals("newer-positive", HomeMemoryMapper.positiveMemoryId(entities))
    }

    @Test
    fun noPositiveMemoryIdReturnsNull() {
        val entities = listOf(
            memory("a", today.atTime(9, 0), summary = "A", isPositiveMemory = null),
            memory("b", today.atTime(10, 0), summary = "B", isPositiveMemory = false)
        )

        assertEquals(null, HomeMemoryMapper.positiveMemoryId(entities))
    }

    private fun memory(
        memoryId: String,
        dateTime: LocalDateTime,
        summary: String = "summary-$memoryId",
        keywords: List<String> = listOf("keyword-$memoryId"),
        isPositiveMemory: Boolean? = null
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
        isPositiveMemory = isPositiveMemory
    )
}
