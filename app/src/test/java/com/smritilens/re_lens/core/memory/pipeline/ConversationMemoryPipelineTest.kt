package com.smritilens.re_lens.core.memory.pipeline

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.conversation.ConversationLanguage
import com.smritilens.re_lens.core.conversation.ConversationMetadata
import com.smritilens.re_lens.core.memory.ConversationSummary
import com.smritilens.re_lens.core.memory.ExtractedEntity
import com.smritilens.re_lens.core.memory.ExtractedEntityType
import com.smritilens.re_lens.core.memory.ExtractedKeyword
import com.smritilens.re_lens.core.memory.KeywordExtractionEngine
import com.smritilens.re_lens.core.memory.KeywordExtractionException
import com.smritilens.re_lens.core.memory.KeywordExtractionResult
import com.smritilens.re_lens.core.memory.SummarizationEngine
import com.smritilens.re_lens.core.memory.SummarizationException
import com.smritilens.re_lens.core.memory.SummarizationResult
import com.smritilens.re_lens.core.memory.builder.MemoryBuildException
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata
import com.smritilens.re_lens.core.memory.builder.MemoryBuildResult
import com.smritilens.re_lens.core.memory.builder.MemoryBuilder
import com.smritilens.re_lens.core.memory.builder.MemoryBuilderImpl
import com.smritilens.re_lens.core.memory.builder.MemoryDraft
import com.smritilens.re_lens.core.memory.builder.MemoryIdGenerator
import com.smritilens.re_lens.core.model.SourceType
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import com.smritilens.re_lens.data.mapper.MemoryMapper
import com.smritilens.re_lens.domain.repository.MemoryRepository
import java.time.Instant
import java.time.ZoneOffset
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [ConversationMemoryPipelineImpl] against recording fakes
 * for every injected dependency. No mocking framework, no Room, no DAO: the
 * seams are exactly the four injected contracts, exactly as production wires
 * them.
 */
class ConversationMemoryPipelineTest {

    private fun pipeline(
        summarizer: FakeSummarizationEngine = FakeSummarizationEngine(),
        keywordExtractor: FakeKeywordExtractionEngine = FakeKeywordExtractionEngine(),
        builder: MemoryBuilder = FakeMemoryBuilder(),
        repo: FakeMemoryRepository = FakeMemoryRepository()
    ): ConversationMemoryPipelineImpl =
        ConversationMemoryPipelineImpl(summarizer, keywordExtractor, builder, repo)

    private fun assertPipelineFailure(
        expectedStage: ConversationMemoryPipelineException.Stage,
        build: () -> ConversationMemoryPipelineImpl,
        repo: FakeMemoryRepository? = null
    ): ConversationMemoryPipelineException {
        val exception = assertThrows(ConversationMemoryPipelineException::class.java) {
            runBlocking { build().process(ARTIFACT) }
        }
        assertEquals(expectedStage, exception.stage)
        if (repo != null) {
            assertEquals(0, repo.insertAttempts)
            assertTrue(repo.inserted.isEmpty())
        }
        return exception
    }

    @Test
    fun happyPath_returnsPersistedEntityAndProvenance() = runBlocking {
        val repo = FakeMemoryRepository()
        val result = pipeline(repo = repo).process(ARTIFACT)

        assertEquals("conv-1", result.conversationId)
        assertEquals(1_000L, result.startTime)
        assertEquals(2_000L, result.endTime)
        assertEquals(950L, result.durationMillis)
        assertEquals(ConversationLanguage.ENGLISH, result.language)
        assertEquals(MemoryMapper.toEntity(DRAFT), result.memory)
        assertEquals(1, repo.insertAttempts)
    }

    @Test
    fun artifactIsPassedToSummarizer() = runBlocking {
        val summarizer = FakeSummarizationEngine()
        pipeline(summarizer = summarizer).process(ARTIFACT)

        assertEquals(listOf(ARTIFACT), summarizer.receivedArtifacts)
    }

    @Test
    fun summaryIsPassedToKeywordExtractor() = runBlocking {
        val extractor = FakeKeywordExtractionEngine()
        pipeline(keywordExtractor = extractor).process(ARTIFACT)

        assertEquals(listOf(SUMMARY), extractor.receivedSummaries)
    }

    @Test
    fun builderReceivesSummaryKeywordResultAndMetadata() = runBlocking {
        val builder = FakeMemoryBuilder()
        pipeline(builder = builder).process(ARTIFACT, DEFAULT_METADATA)

        val call = builder.calls.single()
        assertEquals(SUMMARY, call.first)
        assertEquals(KEYWORD_RESULT, call.second)
        assertSame(DEFAULT_METADATA, call.third)
    }

    @Test
    fun mappedEntityIsPassedToRepositoryInsert() = runBlocking {
        val repo = FakeMemoryRepository()
        pipeline(repo = repo).process(ARTIFACT)

        assertEquals(1, repo.insertAttempts)
        assertEquals(listOf(MemoryMapper.toEntity(DRAFT)), repo.inserted)
    }

    @Test
    fun memoryIdentityComesFromEntityMemoryIdNotRepositoryRowid() = runBlocking {
        val result = pipeline().process(ARTIFACT)

        assertEquals("mem-1", result.memory.memoryId)
        // The repository returned rowid 42L; it is never exposed as identity.
        assertNotEquals("42", result.memory.memoryId)
    }

    @Test
    fun summarizationFailure_mapsToSummarizationStageAndPreservesCause() {
        val summarizer = FakeSummarizationEngine()
        val original = SummarizationException(
            SummarizationException.Type.INFERENCE_FAILURE,
            "model failed"
        )
        summarizer.result = SummarizationResult.Failure(original)
        val repo = FakeMemoryRepository()

        val exception = assertPipelineFailure(
            ConversationMemoryPipelineException.Stage.SUMMARIZATION,
            { pipeline(summarizer = summarizer, repo = repo) },
            repo
        )
        assertSame(original, exception.cause)
    }

    @Test
    fun keywordExtractionException_mapsToKeywordExtractionStageAndPreservesCause() {
        val extractor = FakeKeywordExtractionEngine()
        val original = KeywordExtractionException(
            KeywordExtractionException.Reason.INVALID_INPUT,
            "no text"
        )
        extractor.error = original
        val repo = FakeMemoryRepository()

        val exception = assertPipelineFailure(
            ConversationMemoryPipelineException.Stage.KEYWORD_EXTRACTION,
            { pipeline(keywordExtractor = extractor, repo = repo) },
            repo
        )
        assertSame(original, exception.cause)
    }

    @Test
    fun memoryBuildFailure_mapsToMemoryBuildStageAndPreservesCause() {
        val builder = FakeMemoryBuilder()
        val original = MemoryBuildException(
            MemoryBuildException.Reason.MISSING_TITLE,
            "no title"
        )
        builder.result = MemoryBuildResult.Failure(original)
        val repo = FakeMemoryRepository()

        val exception = assertPipelineFailure(
            ConversationMemoryPipelineException.Stage.MEMORY_BUILD,
            { pipeline(builder = builder, repo = repo) },
            repo
        )
        assertSame(original, exception.cause)
    }

    @Test
    fun repositoryException_mapsToPersistenceStageAndPreservesCause() {
        val repo = FakeMemoryRepository()
        val original = IllegalStateException("db down")
        repo.insertError = original

        val builder = { pipeline(repo = repo) }
        val exception = assertThrows(ConversationMemoryPipelineException::class.java) {
            runBlocking { builder().process(ARTIFACT) }
        }
        assertEquals(ConversationMemoryPipelineException.Stage.PERSISTENCE, exception.stage)
        assertSame(original, exception.cause)
        // Persistence was attempted (once) but its failure prevents any success result.
        assertEquals(1, repo.insertAttempts)
        assertTrue(repo.inserted.isEmpty())
    }

    @Test
    fun persistenceNotAttemptedAfterSummarizationFailure() {
        val summarizer = FakeSummarizationEngine()
        summarizer.result = SummarizationResult.Failure(
            SummarizationException(SummarizationException.Type.INVALID_INPUT, "wrong")
        )
        val repo = FakeMemoryRepository()
        assertPipelineFailure(
            ConversationMemoryPipelineException.Stage.SUMMARIZATION,
            { pipeline(summarizer = summarizer, repo = repo) },
            repo
        )
        assertEquals(0, repo.insertAttempts)
    }

    @Test
    fun persistenceNotAttemptedAfterKeywordFailure() {
        val extractor = FakeKeywordExtractionEngine()
        extractor.error = KeywordExtractionException(KeywordExtractionException.Reason.INVALID_INPUT)
        val repo = FakeMemoryRepository()
        assertPipelineFailure(
            ConversationMemoryPipelineException.Stage.KEYWORD_EXTRACTION,
            { pipeline(keywordExtractor = extractor, repo = repo) },
            repo
        )
        assertEquals(0, repo.insertAttempts)
    }

    @Test
    fun persistenceNotAttemptedAfterMemoryBuildFailure() {
        val builder = FakeMemoryBuilder()
        builder.result = MemoryBuildResult.Failure(
            MemoryBuildException(MemoryBuildException.Reason.EMPTY_SUMMARY)
        )
        val repo = FakeMemoryRepository()
        assertPipelineFailure(
            ConversationMemoryPipelineException.Stage.MEMORY_BUILD,
            { pipeline(builder = builder, repo = repo) },
            repo
        )
        assertEquals(0, repo.insertAttempts)
    }

    @Test
    fun unknownPerson_flowsToBuilderAndEntityPendingReview() = runBlocking {
        val repo = FakeMemoryRepository()
        val realBuilder = MemoryBuilderImpl(MemoryIdGenerator { "mem-unknown" })

        val result = pipeline(builder = realBuilder, repo = repo).process(ARTIFACT)

        assertEquals("mem-unknown", result.memory.memoryId)
        assertNull(result.memory.personId)
        assertTrue(result.memory.isPendingReview)
        assertEquals(1, repo.insertAttempts)
    }

    @Test
    fun knownPerson_flowsToBuilderAndEntityPendingReviewFalse() = runBlocking {
        val repo = FakeMemoryRepository()
        val realBuilder = MemoryBuilderImpl(MemoryIdGenerator { "mem-known" })
        val metadata = MemoryBuildMetadata(personId = "person-1")

        val result = pipeline(builder = realBuilder, repo = repo).process(ARTIFACT, metadata)

        assertEquals("mem-known", result.memory.memoryId)
        assertEquals("person-1", result.memory.personId)
        assertFalse(result.memory.isPendingReview)
        assertEquals(1, repo.insertAttempts)
    }

    @Test
    fun metadataPassedToBuilderUnchanged() = runBlocking {
        val builder = FakeMemoryBuilder()
        val metadata = MemoryBuildMetadata(
            personId = "person-2",
            location = "Seaside Garden",
            importanceScore = 0.8f,
            sourceType = SourceType.CONVERSATION,
            isPositiveMemory = true
        )

        pipeline(builder = builder).process(ARTIFACT, metadata)

        val received = builder.calls.single().third
        assertSame(metadata, received)
        assertEquals("person-2", received.personId)
        assertEquals("Seaside Garden", received.location)
        assertEquals(0.8f, received.importanceScore)
        assertEquals(SourceType.CONVERSATION, received.sourceType)
        assertEquals(true, received.isPositiveMemory)
    }

    @Test
    fun provenanceIsPreservedInResult() = runBlocking {
        val provenance = ConversationArtifact(
            conversationId = "conv-provenance",
            startTime = 10L,
            endTime = 55L,
            durationMillis = 45L,
            fullTranscript = "transcript",
            partialTranscriptHistory = emptyList(),
            language = ConversationLanguage.ENGLISH,
            metadata = ConversationMetadata()
        )
        val result = pipeline().process(provenance)

        assertEquals("conv-provenance", result.conversationId)
        assertEquals(10L, result.startTime)
        assertEquals(55L, result.endTime)
        assertEquals(45L, result.durationMillis)
        assertEquals(ConversationLanguage.ENGLISH, result.language)
    }

    @Test
    fun emptyTranscript_followsSummarizationEngineContract() {
        val summarizer = FakeSummarizationEngine()
        val original = SummarizationException(
            SummarizationException.Type.INVALID_INPUT,
            "Cannot summarize an empty conversation."
        )
        summarizer.result = SummarizationResult.Failure(original)
        val repo = FakeMemoryRepository()

        val exception = assertThrows(ConversationMemoryPipelineException::class.java) {
            runBlocking {
                pipeline(summarizer = summarizer, repo = repo).process(
                    ARTIFACT.copy(fullTranscript = "   ")
                )
            }
        }
        assertEquals(ConversationMemoryPipelineException.Stage.SUMMARIZATION, exception.stage)
        assertSame(original, exception.cause)
        assertEquals(0, repo.insertAttempts)
    }

    @Test
    fun cancellationFromSummarizerPropagatesUnchanged() {
        val summarizer = FakeSummarizationEngine()
        summarizer.throwable = CancellationException("job cancelled")
        val repo = FakeMemoryRepository()

        val cancelled = assertThrows(CancellationException::class.java) {
            runBlocking { pipeline(summarizer = summarizer, repo = repo).process(ARTIFACT) }
        }
        assertEquals("job cancelled", cancelled.message)
        assertEquals(0, repo.insertAttempts)
    }

    @Test
    fun cancellationFromPersistencePropagatesUnchanged() {
        val repo = FakeMemoryRepository()
        repo.insertError = CancellationException("cancelled during insert")

        assertThrows(CancellationException::class.java) {
            runBlocking { pipeline(repo = repo).process(ARTIFACT) }
        }
    }

    @Test
    fun executionOrderIsDeterministic() = runBlocking {
        val log = mutableListOf<String>()
        val summarizer = FakeSummarizationEngine(log)
        val extractor = FakeKeywordExtractionEngine(log)
        val builder = FakeMemoryBuilder(log)
        val repo = FakeMemoryRepository(log)

        pipeline(summarizer, extractor, builder, repo).process(ARTIFACT)

        assertEquals(listOf("summarize", "extract", "build", "insert"), log)
    }

    @Test
    fun duplicateExecutionCreatesTwoMemoriesWithNoDeduplication() = runBlocking {
        val repo = FakeMemoryRepository()
        val impl = pipeline(repo = repo)

        impl.process(ARTIFACT)
        impl.process(ARTIFACT)

        assertEquals(2, repo.insertAttempts)
        assertEquals(2, repo.inserted.size)
    }

    // --- recording fakes (no mocking framework) ---

    private class FakeSummarizationEngine(
        private val log: MutableList<String>? = null
    ) : SummarizationEngine {
        var result: SummarizationResult = SummarizationResult.Success(SUMMARY)
        var throwable: Throwable? = null
        val receivedArtifacts = mutableListOf<ConversationArtifact>()

        override suspend fun summarize(artifact: ConversationArtifact): SummarizationResult {
            log?.add("summarize")
            receivedArtifacts += artifact
            throwable?.let { throw it }
            return result
        }
    }

    private class FakeKeywordExtractionEngine(
        private val log: MutableList<String>? = null
    ) : KeywordExtractionEngine {
        var result: KeywordExtractionResult = KEYWORD_RESULT
        var error: KeywordExtractionException? = null
        val receivedSummaries = mutableListOf<ConversationSummary>()

        override fun extract(summary: ConversationSummary): KeywordExtractionResult {
            log?.add("extract")
            receivedSummaries += summary
            error?.let { throw it }
            return result
        }
    }

    private class FakeMemoryBuilder(
        private val log: MutableList<String>? = null
    ) : MemoryBuilder {
        var result: MemoryBuildResult = MemoryBuildResult.Success(DRAFT)
        val calls = mutableListOf<Triple<ConversationSummary, KeywordExtractionResult, MemoryBuildMetadata>>()

        override fun build(
            summary: ConversationSummary,
            keywords: KeywordExtractionResult,
            metadata: MemoryBuildMetadata
        ): MemoryBuildResult {
            log?.add("build")
            calls += Triple(summary, keywords, metadata)
            return result
        }
    }

    private class FakeMemoryRepository(
        private val log: MutableList<String>? = null
    ) : MemoryRepository {
        val inserted = mutableListOf<MemoryEntity>()
        var insertAttempts = 0
        var insertError: Exception? = null

        override suspend fun insert(memory: MemoryEntity): Long {
            log?.add("insert")
            insertAttempts++
            insertError?.let { throw it }
            inserted += memory
            return 42L
        }

        override fun observeAll(): Flow<List<MemoryEntity>> = flowOf(emptyList())
        override fun observeByPersonId(personId: String): Flow<List<MemoryEntity>> =
            flowOf(emptyList())

        override suspend fun getById(memoryId: String): MemoryEntity? = null
        override suspend fun update(memory: MemoryEntity) = Unit
        override suspend fun delete(memory: MemoryEntity) = Unit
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

        val SUMMARY = ConversationSummary(
            title = "Lunch with Mary",
            summary = "We had lunch with Mary at the garden.",
            bulletPoints = listOf("Visited the garden."),
            generatedAt = 900_000_000_000L,
            processingTimeMillis = 120L,
            modelVersion = "test-model"
        )

        val KEYWORD_RESULT = KeywordExtractionResult(
            keywords = listOf(ExtractedKeyword("mary", ExtractedEntityType.PERSON, 2)),
            people = listOf(ExtractedEntity(ExtractedEntityType.PERSON, "Mary", 2)),
            places = emptyList(),
            dates = emptyList(),
            times = emptyList(),
            actions = emptyList(),
            topics = emptyList(),
            processingTimeMillis = 5L
        )

        val DRAFT = MemoryDraft(
            memoryId = "mem-1",
            personId = null,
            title = "Lunch with Mary",
            summary = "We had lunch with Mary at the garden.",
            keywords = listOf("mary"),
            dateTime = Instant.ofEpochMilli(SUMMARY.generatedAt)
                .atZone(ZoneOffset.UTC)
                .toLocalDateTime(),
            location = null,
            importanceScore = 0.5f,
            sourceType = SourceType.CONVERSATION,
            isPendingReview = true,
            isPositiveMemory = null
        )

        val DEFAULT_METADATA = MemoryBuildMetadata()
    }
}