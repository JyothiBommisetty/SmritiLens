package com.smritilens.re_lens.core.memory

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeywordExtractionEngineTest {

    private val engine = RuleBasedKeywordExtractionEngine()

    private fun summary(
        title: String = "",
        summary: String = "",
        bulletPoints: List<String> = emptyList()
    ): ConversationSummary = ConversationSummary(
        title = title,
        summary = summary,
        bulletPoints = bulletPoints,
        generatedAt = 1_000L,
        processingTimeMillis = 500L,
        modelVersion = "test-model"
    )

    private fun entity(type: ExtractedEntityType, value: String, mentions: Int) =
        ExtractedEntity(type, value, mentions)

    private inline fun <reified T : Exception> assertThrows(block: () -> Unit): T {
        try {
            block()
        } catch (e: Exception) {
            if (e is T) return e
            throw AssertionError(
                "Expected ${T::class.simpleName} but got ${e::class.simpleName}.",
                e
            )
        }
        throw AssertionError("Expected ${T::class.simpleName} but nothing was thrown.")
    }

    @Test
    fun emptySummary_throwsInvalidInput() {
        val e = assertThrows<KeywordExtractionException> { engine.extract(summary()) }
        assertEquals(KeywordExtractionException.Reason.INVALID_INPUT, e.reason)
    }

    @Test
    fun blankSummary_throwsInvalidInput() {
        val e = assertThrows<KeywordExtractionException> {
            engine.extract(summary(title = "   ", summary = " \n\t "))
        }
        assertEquals(KeywordExtractionException.Reason.INVALID_INPUT, e.reason)
    }

    @Test
    fun onlyStopwords_returnsValidEmptyResult() {
        val result = engine.extract(summary(summary = "The is of and with to from a an."))
        assertTrue(result.keywords.isEmpty())
        assertTrue(result.people.isEmpty())
        assertTrue(result.places.isEmpty())
        assertTrue(result.dates.isEmpty())
        assertTrue(result.times.isEmpty())
        assertTrue(result.actions.isEmpty())
        assertTrue(result.topics.isEmpty())
        assertTrue("processingTimeMillis must be recorded.", result.processingTimeMillis >= 0L)
    }

    @Test
    fun repeatedWords_areDeduplicated() {
        val result = engine.extract(
            summary(summary = "The garden and the garden and the garden were lovely.")
        )
        assertEquals(listOf(entity(ExtractedEntityType.PLACE, "garden", 3)), result.places)
        assertEquals(1, result.keywords.count { it.word == "garden" })
        assertEquals(3, result.keywords.first { it.word == "garden" }.mentions)
    }

    @Test
    fun duplicateEntities_areMerged() {
        val result = engine.extract(
            summary(summary = "Mary Smith came home. Mary Smith later went to the garden.")
        )
        assertEquals(listOf(entity(ExtractedEntityType.PERSON, "Mary Smith", 2)), result.people)
    }

    @Test
    fun mixedCapitalization_normalizesKeywords() {
        val result = engine.extract(
            summary(summary = "Garden garden GARDEN were visited today.")
        )
        assertEquals(listOf(entity(ExtractedEntityType.PLACE, "garden", 3)), result.places)
        assertEquals(1, result.keywords.count { it.word == "garden" })
    }

    @Test
    fun dateExtraction_normalizesToCanonicalForms() {
        val result = engine.extract(
            summary(
                summary = "We met on 2025-03-04 and again on March 4, 2025. " +
                    "Also on 05/06/2023 and last Monday."
            )
        )
        assertEquals(
            listOf(
                entity(ExtractedEntityType.DATE, "2025-03-04", 2),
                entity(ExtractedEntityType.DATE, "2023-05-06", 1),
                entity(ExtractedEntityType.DATE, "monday", 1)
            ),
            result.dates
        )
    }

    @Test
    fun timeExtraction_normalizesTo24Hour() {
        val result = engine.extract(
            summary(summary = "We left at 10:30 AM and returned at 2pm. Dinner at 07:15.")
        )
        assertEquals(
            listOf(
                entity(ExtractedEntityType.TIME, "07:15", 1),
                entity(ExtractedEntityType.TIME, "10:30", 1),
                entity(ExtractedEntityType.TIME, "14:00", 1)
            ),
            result.times
        )
    }

    @Test
    fun actionExtraction_normalizesVerbForms() {
        val result = engine.extract(
            summary(
                summary = "She visited the garden and visited the park. " +
                    "She also visited the hospital."
            )
        )
        assertEquals(listOf(entity(ExtractedEntityType.ACTION, "visit", 3)), result.actions)
    }

    @Test
    fun personExtraction_detectsCapitalizedRuns() {
        val result = engine.extract(
            summary(summary = "Dr Watson met Mary Smith at the hospital.")
        )
        assertEquals(
            listOf(
                entity(ExtractedEntityType.PERSON, "Dr Watson", 1),
                entity(ExtractedEntityType.PERSON, "Mary Smith", 1)
            ),
            result.people
        )
        assertEquals(listOf(entity(ExtractedEntityType.PLACE, "hospital", 1)), result.places)
    }

    @Test
    fun unknownTokens_areTaggedUnknown() {
        val result = engine.extract(summary(summary = "The iphone12 and a camera are here."))
        assertTrue(
            result.keywords.any {
                it.word == "iphone12" && it.type == ExtractedEntityType.UNKNOWN
            }
        )
        assertTrue(result.topics.any { it.value == "camera" })
    }

    @Test
    fun bulletPoints_areIncluded() {
        val result = engine.extract(
            summary(
                title = "Afternoon",
                summary = "We rested.",
                bulletPoints = listOf("Watered the garden", "Called Mary Smith")
            )
        )
        assertTrue(result.places.any { it.value == "garden" })
        assertTrue(result.actions.any { it.value == "water" })
        assertTrue(result.people.any { it.value == "Mary Smith" })
    }

    @Test
    fun deterministic_sameInputYieldsSameResult() {
        val engine = RuleBasedKeywordExtractionEngine().apply { nowNanos = { 1_000_000_000L } }
        val sample = summary(
            title = "Morning at the park",
            summary = "Mary Smith visited the park at 10:30 on 2025-03-04 and took a walk.",
            bulletPoints = listOf("Watched the birds", "Cooked lunch")
        )
        assertEquals(engine.extract(sample), engine.extract(sample))
    }
}
