package com.smritilens.re_lens.core.memory.search

import com.smritilens.re_lens.core.model.SourceType
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import com.smritilens.re_lens.domain.repository.MemoryRepository
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [MemorySearchEngineImpl] against a fake
 * [MemoryRepository]. The engine must only ever talk to the repository, never
 * the DAO, so a repository fake is the correct seam.
 */
class MemorySearchEngineTest {

    private fun memory(
        memoryId: String,
        personId: String? = null,
        summary: String = "We had lunch with the family at the seaside.",
        keywords: List<String> = emptyList(),
        dateTime: LocalDateTime = LocalDateTime.of(2025, 3, 4, 10, 30),
        location: String? = null,
        importanceScore: Float? = null,
        sourceType: SourceType = SourceType.CONVERSATION,
        isPendingReview: Boolean = personId == null,
        isPositiveMemory: Boolean? = null
    ): MemoryEntity = MemoryEntity(
        memoryId = memoryId,
        personId = personId,
        summary = summary,
        keywords = keywords,
        dateTime = dateTime,
        location = location,
        importanceScore = importanceScore,
        sourceType = sourceType,
        isPendingReview = isPendingReview,
        isPositiveMemory = isPositiveMemory
    )

    private fun engine(vararg entities: MemoryEntity): MemorySearchEngineImpl =
        MemorySearchEngineImpl(FakeMemoryRepository(entities.toList()))

    @Test
    fun emptyDatabase_returnsEmptyResults() = runBlocking {
        val engine = engine()

        assertTrue(engine.search(MemorySearchQuery(textQuery = "doctor")).isEmpty())
        assertTrue(engine.search(MemorySearchQuery()).isEmpty())
    }

    @Test
    fun emptyQuery_returnsAllMemoriesSortedByDateDesc() = runBlocking {
        val engine = engine(
            memory("oldest", dateTime = LocalDateTime.of(2025, 3, 2, 9, 0)),
            memory("newest", dateTime = LocalDateTime.of(2025, 3, 8, 9, 0)),
            memory("middle", dateTime = LocalDateTime.of(2025, 3, 5, 9, 0))
        )

        val results = engine.search(MemorySearchQuery())

        assertEquals(listOf("newest", "middle", "oldest"), results.map { it.memory.memoryId })
        assertTrue(results.all { it.matchReason == MemoryMatchReason.UNRESTRICTED })
        assertTrue(results.all { it.relevanceScore == MemorySearchEngineImpl.UNRESTRICTED_WEIGHT })
    }

    @Test
    fun textQuery_matchesSummaryWord() = runBlocking {
        val engine = engine(
            memory("m1", summary = "We visited the beach together."),
            memory("m2", summary = "The meeting was indoors.")
        )

        val results = engine.search(MemorySearchQuery(textQuery = "beach"))

        assertEquals(listOf("m1"), results.map { it.memory.memoryId })
        assertEquals(MemoryMatchReason.SUMMARY_MATCH, results.single().matchReason)
    }

    @Test
    fun textQuery_isCaseInsensitive() = runBlocking {
        val engine = engine(
            memory("kw", summary = "Plain.", keywords = listOf("doctor")),
            memory("summary", summary = "The DOCTOR arrived late.")
        )

        val viaKeyword = engine.search(MemorySearchQuery(textQuery = "DOCTOR"))
            .filter { it.memory.memoryId == "kw" }
            .single()
        assertEquals(MemoryMatchReason.KEY_MATCH, viaKeyword.matchReason)
        assertEquals(listOf("doctor"), viaKeyword.matchedKeywords)

        val viaSummary = engine.search(MemorySearchQuery(textQuery = "dOcToR"))
            .filter { it.memory.memoryId == "summary" }
            .single()
        assertEquals(MemoryMatchReason.SUMMARY_MATCH, viaSummary.matchReason)
    }

    @Test
    fun keywordFilter_matchesExactStoredKeywordOnly() = runBlocking {
        val engine = engine(memory("m1", keywords = listOf("doctor", "hospital")))

        val exact = engine.search(MemorySearchQuery(keywords = listOf("Doctor")))
        assertEquals(listOf("m1"), exact.map { it.memory.memoryId })
        assertEquals(MemoryMatchReason.KEY_MATCH, exact.single().matchReason)
        assertEquals(listOf("doctor"), exact.single().matchedKeywords)

        val partial = engine.search(MemorySearchQuery(keywords = listOf("doct")))
        assertTrue(partial.isEmpty())
    }

    @Test
    fun personFilter_returnsOnlyThatPersonsMemories() = runBlocking {
        val engine = engine(
            memory("p1a", personId = "person-1"),
            memory("p2", personId = "person-2")
        )

        val results = engine.search(MemorySearchQuery(personId = "person-1"))

        assertEquals(listOf("p1a"), results.map { it.memory.memoryId })
        assertEquals(MemoryMatchReason.PERSON_MATCH, results.single().matchReason)
    }

    @Test
    fun textQuery_matchesPersonAssociation() = runBlocking {
        val engine = engine(memory("m1", personId = "rahul"))

        val results = engine.search(MemorySearchQuery(textQuery = "rahul"))

        assertEquals(listOf("m1"), results.map { it.memory.memoryId })
        assertEquals(MemoryMatchReason.PERSON_MATCH, results.single().matchReason)
    }

    @Test
    fun startDateFilter_excludesOlderMemories() = runBlocking {
        val engine = engine(
            memory("early", dateTime = LocalDateTime.of(2025, 3, 4, 9, 0)),
            memory("late", dateTime = LocalDateTime.of(2025, 3, 6, 9, 0))
        )

        val results = engine.search(MemorySearchQuery(startDate = LocalDate.of(2025, 3, 5)))

        assertEquals(listOf("late"), results.map { it.memory.memoryId })
        assertEquals(MemoryMatchReason.DATE_MATCH, results.single().matchReason)
    }

    @Test
    fun endDateFilter_excludesNewerMemories() = runBlocking {
        val engine = engine(
            memory("early", dateTime = LocalDateTime.of(2025, 3, 4, 9, 0)),
            memory("late", dateTime = LocalDateTime.of(2025, 3, 6, 9, 0))
        )

        val results = engine.search(MemorySearchQuery(endDate = LocalDate.of(2025, 3, 5)))

        assertEquals(listOf("early"), results.map { it.memory.memoryId })
        assertEquals(MemoryMatchReason.DATE_MATCH, results.single().matchReason)
    }

    @Test
    fun dateRange_isInclusiveAndSupportsExactDay() = runBlocking {
        val engine = engine(
            memory("onStart", dateTime = LocalDateTime.of(2025, 3, 3, 9, 0)),
            memory("inside", dateTime = LocalDateTime.of(2025, 3, 4, 9, 0)),
            memory("onEnd", dateTime = LocalDateTime.of(2025, 3, 5, 9, 0)),
            memory("after", dateTime = LocalDateTime.of(2025, 3, 6, 9, 0))
        )

        val range = engine.search(
            MemorySearchQuery(
                startDate = LocalDate.of(2025, 3, 3),
                endDate = LocalDate.of(2025, 3, 5)
            )
        )
        assertEquals(
            setOf("onStart", "inside", "onEnd"),
            range.map { it.memory.memoryId }.toSet()
        )

        val exactDay = engine.search(
            MemorySearchQuery(
                startDate = LocalDate.of(2025, 3, 4),
                endDate = LocalDate.of(2025, 3, 4)
            )
        )
        assertEquals(listOf("inside"), exactDay.map { it.memory.memoryId })
    }

    @Test
    fun combinedFilters_requireAllDimensions() = runBlocking {
        val engine = engine(
            memory("matches", personId = "person-1", summary = "beach day", dateTime = LocalDateTime.of(2025, 3, 4, 9, 0)),
            memory("wrongPerson", personId = "person-2", summary = "beach day", dateTime = LocalDateTime.of(2025, 3, 4, 9, 0)),
            memory("wrongDate", personId = "person-1", summary = "beach day", dateTime = LocalDateTime.of(2025, 3, 9, 9, 0)),
            memory("wrongText", personId = "person-1", summary = "office day", dateTime = LocalDateTime.of(2025, 3, 4, 9, 0))
        )

        val results = engine.search(
            MemorySearchQuery(
                textQuery = "beach",
                personId = "person-1",
                startDate = LocalDate.of(2025, 3, 3),
                endDate = LocalDate.of(2025, 3, 5)
            )
        )

        assertEquals(listOf("matches"), results.map { it.memory.memoryId })
    }

    @Test
    fun noMatchingMemories_returnsEmpty() = runBlocking {
        val engine = engine(
            memory("m1", summary = "A quiet evening.", keywords = listOf("home")),
            memory("m2", personId = "person-1")
        )

        assertTrue(engine.search(MemorySearchQuery(textQuery = "nonexistent")).isEmpty())
        assertTrue(engine.search(MemorySearchQuery(personId = "person-9")).isEmpty())
        assertTrue(
            engine.search(
                MemorySearchQuery(startDate = LocalDate.of(2030, 1, 1))
            ).isEmpty()
        )
    }

    @Test
    fun multipleMatchingMemories_returnsAll() = runBlocking {
        val engine = engine(
            memory("m1", summary = "beach walk"),
            memory("m2", summary = "beach picnic"),
            memory("m3", summary = "beach sunset")
        )

        val results = engine.search(MemorySearchQuery(textQuery = "beach"))

        assertEquals(3, results.size)
        assertTrue(results.all { it.matchReason == MemoryMatchReason.SUMMARY_MATCH })
    }

    @Test
    fun repeatedSearches_areDeterministic() = runBlocking {
        val engine = engine(
            memory("a", summary = "beach day", dateTime = LocalDateTime.of(2025, 3, 5, 9, 0)),
            memory("b", summary = "beach day", dateTime = LocalDateTime.of(2025, 3, 4, 9, 0)),
            memory("c", summary = "beach day", dateTime = LocalDateTime.of(2025, 3, 4, 9, 0))
        )
        val query = MemorySearchQuery(textQuery = "beach")

        val first = engine.search(query)
        val second = engine.search(query)

        assertEquals(first, second)
        assertEquals(listOf("a", "b", "c"), first.map { it.memory.memoryId })
    }

    @Test
    fun relevanceScore_ordersExactKeywordAboveSummaryMatch() = runBlocking {
        val engine = engine(
            memory("byKeyword", keywords = listOf("doctor"), summary = "Routine check."),
            memory("bySummary", summary = "We met the doctor today.")
        )

        val results = engine.search(MemorySearchQuery(textQuery = "doctor"))

        assertEquals(
            listOf("byKeyword", "bySummary"),
            results.map { it.memory.memoryId }
        )
        assertEquals(MemoryMatchReason.KEY_MATCH, results[0].matchReason)
        assertEquals(MemoryMatchReason.SUMMARY_MATCH, results[1].matchReason)
        assertTrue(results[0].relevanceScore > results[1].relevanceScore)
        assertEquals(
            MemorySearchEngineImpl.KEY_MATCH_WEIGHT + MemorySearchEngineImpl.EXACT_KEYWORD_BONUS,
            results[0].relevanceScore,
            0f
        )
        assertEquals(
            MemorySearchEngineImpl.SUMMARY_MATCH_WEIGHT + MemorySearchEngineImpl.SUMMARY_WORD_BONUS,
            results[1].relevanceScore,
            0f
        )
    }

    @Test
    fun duplicateKeywordHandling_dedupesAndWeightsOnce() = runBlocking {
        val engine = engine(memory("m1", keywords = listOf("doctor")))

        val results = engine.search(MemorySearchQuery(keywords = listOf("doctor", "doctor")))

        assertEquals(1, results.size)
        assertEquals(listOf("doctor"), results.single().matchedKeywords)
        assertEquals(
            MemorySearchEngineImpl.KEY_MATCH_WEIGHT + MemorySearchEngineImpl.EXACT_KEYWORD_BONUS,
            results.single().relevanceScore,
            0f
        )
    }

    @Test
    fun partialKeywordMatch_usesLowerTierWithBoost() = runBlocking {
        val engine = engine(memory("m1", keywords = listOf("hospital"), summary = "Clean visit."))

        val results = engine.search(MemorySearchQuery(textQuery = "hosp"))

        assertEquals(1, results.size)
        assertEquals(MemoryMatchReason.PARTIAL_KEYWORD_MATCH, results.single().matchReason)
        assertEquals(listOf("hospital"), results.single().matchedKeywords)
        assertEquals(
            MemorySearchEngineImpl.PARTIAL_KEYWORD_MATCH_WEIGHT + MemorySearchEngineImpl.PARTIAL_KEYWORD_BONUS,
            results.single().relevanceScore,
            0f
        )
    }

    @Test
    fun limit_capsRankedResults() = runBlocking {
        val engine = engine(
            memory("m1", summary = "beach walk"),
            memory("m2", summary = "beach picnic"),
            memory("m3", summary = "beach sunset")
        )

        val results = engine.search(MemorySearchQuery(textQuery = "beach", limit = 2))

        assertEquals(2, results.size)
    }

    @Test
    fun invalidDateRange_throwsTypedException() {
        val engine = engine(memory("m1"))

        val exception = assertThrows(MemorySearchException.InvalidDateRange::class.java) {
            runBlocking {
                engine.search(
                    MemorySearchQuery(
                        startDate = LocalDate.of(2025, 3, 6),
                        endDate = LocalDate.of(2025, 3, 5)
                    )
                )
            }
        }

        assertEquals(LocalDate.of(2025, 3, 6), exception.startDate)
        assertEquals(LocalDate.of(2025, 3, 5), exception.endDate)
    }

    private class FakeMemoryRepository(
        initial: List<MemoryEntity>
    ) : MemoryRepository {

        private val memories = initial.toMutableList()

        override fun observeAll(): Flow<List<MemoryEntity>> = flowOf(memories.toList())

        override fun observeByPersonId(personId: String): Flow<List<MemoryEntity>> =
            flowOf(memories.filter { it.personId == personId })

        override suspend fun getById(memoryId: String): MemoryEntity? =
            memories.firstOrNull { it.memoryId == memoryId }

        override suspend fun insert(memory: MemoryEntity): Long {
            memories += memory
            return 0L
        }

        override suspend fun update(memory: MemoryEntity) {
            val index = memories.indexOfFirst { it.memoryId == memory.memoryId }
            if (index >= 0) memories[index] = memory
        }

        override suspend fun delete(memory: MemoryEntity) {
            memories.removeAll { it.memoryId == memory.memoryId }
        }
    }
}