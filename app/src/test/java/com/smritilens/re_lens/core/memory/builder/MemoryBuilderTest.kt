package com.smritilens.re_lens.core.memory.builder

import com.smritilens.re_lens.core.memory.ConversationSummary
import com.smritilens.re_lens.core.memory.ExtractedEntityType
import com.smritilens.re_lens.core.memory.ExtractedKeyword
import com.smritilens.re_lens.core.memory.KeywordExtractionResult
import com.smritilens.re_lens.core.model.SourceType
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryBuilderTest {

    private fun builder(id: String = "mem-1"): MemoryBuilderImpl =
        MemoryBuilderImpl(MemoryIdGenerator { id })

    private fun summary(
        title: String = "Morning at the park",
        summary: String = "Mary Smith visited the garden and the hospital.",
        generatedAt: Long = 1_000L
    ): ConversationSummary = ConversationSummary(
        title = title,
        summary = summary,
        bulletPoints = listOf("Watered the garden", "Called Mary Smith"),
        generatedAt = generatedAt,
        processingTimeMillis = 500L,
        modelVersion = "test-model"
    )

    private fun keywords(vararg words: String): KeywordExtractionResult =
        KeywordExtractionResult(
            keywords = words.map { ExtractedKeyword(it, ExtractedEntityType.TOPIC, 1) },
            people = emptyList(),
            places = emptyList(),
            dates = emptyList(),
            times = emptyList(),
            actions = emptyList(),
            topics = emptyList(),
            processingTimeMillis = 1L
        )

    private fun success(result: MemoryBuildResult): MemoryDraft =
        (result as? MemoryBuildResult.Success)?.draft
            ?: throw AssertionError("Expected Success, got: ${(result as? MemoryBuildResult.Failure)?.error}")

    private fun failure(result: MemoryBuildResult): MemoryBuildException =
        (result as? MemoryBuildResult.Failure)?.error
            ?: throw AssertionError("Expected a typed Failure.")

    @Test
    fun normalConversation_buildsMemoryDraft() {
        val result = builder().build(
            summary = summary(),
            keywords = keywords("garden", "park"),
            metadata = MemoryBuildMetadata(personId = "person-1")
        )

        val draft = success(result)
        assertEquals("mem-1", draft.memoryId)
        assertEquals("person-1", draft.personId)
        assertEquals(SourceType.CONVERSATION, draft.sourceType)
        assertEquals(
            Instant.ofEpochMilli(1_000L).atZone(ZoneOffset.UTC).toLocalDateTime(),
            draft.dateTime
        )
        assertFalse(draft.isPendingReview)
    }

    @Test
    fun summaryAndKeywords_areTransferred() {
        val draft = success(
            builder().build(
                summary = summary(title = "Title A", summary = "Summary body."),
                keywords = keywords("garden", "park", "garden")
            )
        )

        assertEquals("Title A", draft.title)
        assertEquals("Summary body.", draft.summary)
        assertEquals(listOf("garden", "park"), draft.keywords)
    }

    @Test
    fun personId_isPreserved() {
        val draft = success(
            builder().build(
                summary(),
                keywords("walk"),
                MemoryBuildMetadata(personId = "person-77")
            )
        )

        assertEquals("person-77", draft.personId)
        assertFalse(draft.isPendingReview)
    }

    @Test
    fun unknownPerson_setsPendingReview() {
        val draft = success(
            builder().build(summary(), keywords("walk"))
        )

        assertNull(draft.personId)
        assertTrue(draft.isPendingReview)
    }

    @Test
    fun knownPerson_clearsPendingReview() {
        val draft = success(
            builder().build(
                summary(),
                keywords("walk"),
                MemoryBuildMetadata(personId = "person-1")
            )
        )

        assertFalse(draft.isPendingReview)
    }

    @Test
    fun defaultImportanceScore_isApplied() {
        val draft = success(builder().build(summary(), keywords("walk")))

        assertEquals(MemoryBuilderImpl.DEFAULT_IMPORTANCE_SCORE, draft.importanceScore, 0f)
    }

    @Test
    fun sourceType_isConversation() {
        val draft = success(builder().build(summary(), keywords("walk")))
        assertEquals(SourceType.CONVERSATION, draft.sourceType)
    }

    @Test
    fun positiveMemoryFlag_isPreserved() {
        val positive = success(
            builder().build(
                summary(),
                keywords("walk"),
                MemoryBuildMetadata(isPositiveMemory = true)
            )
        )
        assertTrue(positive.isPositiveMemory == true)

        val default = success(builder().build(summary(), keywords("walk")))
        assertNull(default.isPositiveMemory)
    }

    @Test
    fun emptyKeywords_areAllowed() {
        val draft = success(builder().build(summary(), keywords()))
        assertTrue(draft.keywords.isEmpty())
    }

    @Test
    fun emptySummary_returnsTypedFailure() {
        val error = failure(
            builder().build(
                summary(summary = "   "),
                keywords("walk")
            )
        )
        assertEquals(MemoryBuildException.Reason.EMPTY_SUMMARY, error.reason)
    }

    @Test
    fun missingTitle_returnsTypedFailure() {
        val error = failure(
            builder().build(
                summary(title = ""),
                keywords("walk")
            )
        )
        assertEquals(MemoryBuildException.Reason.MISSING_TITLE, error.reason)
    }

    @Test
    fun invalidImportanceScore_returnsTypedFailure() {
        val error = failure(
            builder().build(
                summary(),
                keywords("walk"),
                MemoryBuildMetadata(importanceScore = 1.5f)
            )
        )
        assertEquals(MemoryBuildException.Reason.INVALID_IMPORTANCE_SCORE, error.reason)
    }

    @Test
    fun deterministicBuilder_sameInputsSameDraft() {
        val tags = summary()
        val terms = keywords("garden", "park")
        val metadata = MemoryBuildMetadata(personId = "person-1", location = "garden")
        val fixed = builder(id = "mem-fixed")

        assertEquals(
            success(fixed.build(tags, terms, metadata)),
            success(fixed.build(tags, terms, metadata))
        )
    }

    @Test
    fun onlyMemoryId_variesAcrossBuilds() {
        var id = "id-0"
        val builder = MemoryBuilderImpl(MemoryIdGenerator { id })
        val tags = summary()
        val terms = keywords("garden")

        val first = success(builder.build(tags, terms))
        id = "id-1"
        val second = success(builder.build(tags, terms))

        assertEquals("id-0", first.memoryId)
        assertEquals("id-1", second.memoryId)
        assertNotEquals(first, second)
        assertEquals(first.copy(memoryId = "id-1"), second)
    }

    @Test
    fun invalidPersonId_returnsTypedFailure() {
        val error = failure(
            builder().build(
                summary(),
                keywords("walk"),
                MemoryBuildMetadata(personId = "   ")
            )
        )
        assertEquals(MemoryBuildException.Reason.INVALID_PERSON_ID, error.reason)
    }

    @Test
    fun nonConversationSource_returnsTypedFailure() {
        val error = failure(
            builder().build(
                summary(),
                keywords("walk"),
                MemoryBuildMetadata(sourceType = SourceType.MANUAL)
            )
        )
        assertEquals(MemoryBuildException.Reason.UNSUPPORTED_SOURCE, error.reason)
    }
}