package com.smritilens.re_lens.feature.conversation.session

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.conversation.ConversationLanguage
import com.smritilens.re_lens.core.conversation.ConversationMetadata
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipeline
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipelineException
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipelineException.Stage
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipelineResult
import com.smritilens.re_lens.core.model.SourceType
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import java.time.LocalDateTime
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [ConversationMemoryProcessor] against a recording fake
 * pipeline (no mocking framework, no coroutines-test, no Room).
 */
class ConversationMemoryProcessorTest {

    private fun processor(pipeline: FakeConversationMemoryPipeline = FakeConversationMemoryPipeline()) =
        ConversationMemoryProcessor(pipeline)

    @Test
    fun success_returnsMemorySaved() = runBlocking {
        val message = processor().process(ARTIFACT)

        assertEquals("Memory saved", message)
    }

    @Test
    fun summarizationFailure_returnsSafeStageMessage() = runBlocking {
        val pipeline = FakeConversationMemoryPipeline().apply {
            error = ConversationMemoryPipelineException(Stage.SUMMARIZATION, "model failed")
        }

        assertEquals("Memory summarization failed.", processor(pipeline).process(ARTIFACT))
    }

    @Test
    fun keywordExtractionFailure_returnsSafeStageMessage() = runBlocking {
        val pipeline = FakeConversationMemoryPipeline().apply {
            error = ConversationMemoryPipelineException(Stage.KEYWORD_EXTRACTION, "no text")
        }

        assertEquals("Memory keyword extraction failed.", processor(pipeline).process(ARTIFACT))
    }

    @Test
    fun memoryBuildFailure_returnsSafeStageMessage() = runBlocking {
        val pipeline = FakeConversationMemoryPipeline().apply {
            error = ConversationMemoryPipelineException(Stage.MEMORY_BUILD, "no title")
        }

        assertEquals("Memory creation failed.", processor(pipeline).process(ARTIFACT))
    }

    @Test
    fun persistenceFailure_returnsSafeStageMessage() = runBlocking {
        val pipeline = FakeConversationMemoryPipeline().apply {
            error = ConversationMemoryPipelineException(Stage.PERSISTENCE, "db down")
        }

        assertEquals("Memory could not be saved.", processor(pipeline).process(ARTIFACT))
    }

    @Test
    fun originalExceptionDetailsAreNotExposedInReturnedMessage() = runBlocking {
        val sensitive = "secret internal detail: stack trace"
        val pipeline = FakeConversationMemoryPipeline().apply {
            error = ConversationMemoryPipelineException(Stage.SUMMARIZATION, sensitive)
        }

        val message = processor(pipeline).process(ARTIFACT)

        assertTrue(!message.contains(sensitive))
        assertEquals("Memory summarization failed.", message)
    }

    @Test
    fun artifactIsForwardedToPipelineUnchanged() = runBlocking {
        val pipeline = FakeConversationMemoryPipeline()
        val metadata = MemoryBuildMetadata(personId = "person-1")

        processor(pipeline).process(ARTIFACT, metadata)

        val call = pipeline.calls.single()
        assertSame(ARTIFACT, call.first)
        assertSame(metadata, call.second)
    }

    @Test
    fun defaultMetadataIsForwardedToPipeline() = runBlocking {
        val pipeline = FakeConversationMemoryPipeline()

        processor(pipeline).process(ARTIFACT)

        val metadata = pipeline.calls.single().second
        assertEquals(null, metadata.personId)
        assertEquals(SourceType.CONVERSATION, metadata.sourceType)
        assertEquals(null, metadata.isPositiveMemory)
    }

    @Test
    fun cancellationPropagatesUnchanged() = runBlocking {
        val pipeline = FakeConversationMemoryPipeline().apply {
            error = CancellationException("job cancelled")
        }

        val cancelled = assertThrows(CancellationException::class.java) {
            runBlocking { processor(pipeline).process(ARTIFACT) }
        }
        assertEquals("job cancelled", cancelled.message)
    }

    @Test
    fun unexpectedFailure_returnsGenericSafeMessage() = runBlocking {
        val pipeline = FakeConversationMemoryPipeline().apply {
            error = IllegalStateException("boom")
        }

        val message = processor(pipeline).process(ARTIFACT)

        assertEquals("Memory could not be saved.", message)
        assertTrue(!message.contains("boom"))
    }

    private class FakeConversationMemoryPipeline : ConversationMemoryPipeline {
        var error: Throwable? = null
        val calls = mutableListOf<Pair<ConversationArtifact, MemoryBuildMetadata>>()

        override suspend fun process(
            artifact: ConversationArtifact,
            metadata: MemoryBuildMetadata
        ): ConversationMemoryPipelineResult {
            calls += artifact to metadata
            error?.let { throw it }
            return SUCCESS_RESULT
        }
    }

    private companion object {
        val ARTIFACT = ConversationArtifact(
            conversationId = "conv-1",
            startTime = 1_000L,
            endTime = 2_000L,
            durationMillis = 950L,
            fullTranscript = "We had lunch with Mary at the seaside garden.",
            partialTranscriptHistory = listOf(
                "We had lunch",
                "We had lunch with Mary at the seaside garden."
            ),
            language = ConversationLanguage.ENGLISH,
            metadata = ConversationMetadata(title = "Lunch", speaker = "Mary")
        )

        val MEMORY = MemoryEntity(
            memoryId = "mem-1",
            personId = null,
            summary = "We had lunch with Mary at the garden.",
            keywords = listOf("mary"),
            dateTime = LocalDateTime.of(2026, 1, 1, 10, 0),
            location = null,
            importanceScore = 0.5f,
            sourceType = SourceType.CONVERSATION,
            isPendingReview = true,
            isPositiveMemory = null
        )

        val SUCCESS_RESULT = ConversationMemoryPipelineResult(
            conversationId = "conv-1",
            startTime = 1_000L,
            endTime = 2_000L,
            durationMillis = 950L,
            language = ConversationLanguage.ENGLISH,
            memory = MEMORY
        )
    }
}
