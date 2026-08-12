package com.smritilens.re_lens.feature.conversation.durability

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.conversation.ConversationLanguage
import com.smritilens.re_lens.core.conversation.ConversationMetadata
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipeline
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipelineException
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipelineResult
import com.smritilens.re_lens.core.memory.reminder.ReminderDraft
import com.smritilens.re_lens.core.memory.reminder.ReminderEngine
import com.smritilens.re_lens.core.memory.reminder.ReminderExtractionException
import com.smritilens.re_lens.core.memory.reminder.ReminderExtractionResult
import com.smritilens.re_lens.core.model.SourceType
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import com.smritilens.re_lens.data.mapper.ReminderMapper
import com.smritilens.re_lens.domain.repository.ReminderRepository
import com.smritilens.re_lens.feature.conversation.session.ConversationMemoryProcessor
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [ConversationArtifactProcessor] against a recording fake
 * store + fake pipeline (no mocking framework, no coroutines-test, no Room).
 *
 * The processor's `coroutineContext` seam is pointed at
 * `Dispatchers.Unconfined` and the retry backoff is disabled, so processing is
 * deterministic and synchronous on the test thread. Status transitions are
 * observed through the synchronous [ConversationArtifactProcessor.onStatus]
 * seam (a concurrently-collected [StateFlow] conflates the rapid synchronous
 * transitions and cannot observe them deterministically).
 */
class ConversationArtifactProcessorTest {

    private fun processor(
        store: FakeStore,
        pipeline: FakeConversationMemoryPipeline,
        reminders: FakeReminderRepository = FakeReminderRepository(store.events),
        engine: FakeReminderEngine = FakeReminderEngine(ReminderExtractionResult.NoReminder),
        retryDelayMillis: Long = 0L
    ): ConversationArtifactProcessor =
        ConversationArtifactProcessor(
            store = store,
            memoryProcessor = ConversationMemoryProcessor(pipeline),
            reminderEngine = engine,
            reminderRepository = reminders,
            retryDelayMillis = retryDelayMillis
        ).apply {
            coroutineContext = SupervisorJob() + Dispatchers.Unconfined
        }

    @Test
    fun submit_stagesArtifactBeforePipeline() {
        val store = FakeStore()
        val pipeline = FakeConversationMemoryPipeline()
        pipeline.events = store.events
        val processor = processor(store, pipeline)

        val result = processor.submit(ARTIFACT, METADATA)

        assertEquals(ConversationArtifactSubmissionResult.Accepted, result)
        assertEquals(listOf("stage", "process", "complete"), store.events)
    }

    @Test
    fun success_deletesStagedCopyAndEmitsSavedStatus() {
        val store = FakeStore()
        val pipeline = FakeConversationMemoryPipeline()
        val processor = processor(store, pipeline)
        val transitions = mutableListOf<ConversationMemoryStatus>()
        processor.onStatus = { transitions += it }

        val result = processor.submit(ARTIFACT, METADATA)

        assertEquals(ConversationArtifactSubmissionResult.Accepted, result)
        assertEquals(listOf(ARTIFACT.conversationId), store.completedIds)
        assertTrue(store.pending().isEmpty())
        assertEquals(
            listOf(
                ConversationMemoryStatus.Processing,
                ConversationMemoryStatus.Saved("Memory saved"),
                ConversationMemoryStatus.Idle
            ),
            transitions
        )
    }

    @Test
    fun failure_keepsStagedCopyAndEmitsFailedStatus() {
        val store = FakeStore()
        val pipeline = FakeConversationMemoryPipeline().apply { failAlways = true }
        val processor = processor(store, pipeline)
        val transitions = mutableListOf<ConversationMemoryStatus>()
        processor.onStatus = { transitions += it }

        processor.submit(ARTIFACT, METADATA)

        assertTrue(store.completedIds.isEmpty())
        assertEquals(
            listOf(ARTIFACT.conversationId),
            store.pending().map { it.artifact.conversationId }
        )
        assertEquals(3, pipeline.calls)
        assertEquals(
            listOf(
                ConversationMemoryStatus.Processing,
                ConversationMemoryStatus.Failed("Memory summarization failed."),
                ConversationMemoryStatus.Idle
            ),
            transitions
        )
    }

    @Test
    fun boundedRetry_succeedsAfterTransientFailures() {
        val store = FakeStore()
        val pipeline = FakeConversationMemoryPipeline().apply { failFor = 2 }
        val processor = processor(store, pipeline)

        val result = processor.submit(ARTIFACT, METADATA)

        assertEquals(ConversationArtifactSubmissionResult.Accepted, result)
        assertEquals(3, pipeline.calls)
        assertEquals(listOf(ARTIFACT.conversationId), store.completedIds)
        assertTrue(store.pending().isEmpty())
    }

    @Test
    fun retryExhaustion_keepsStagedForReplayByNextProcess() {
        val store = FakeStore()
        val failing = FakeConversationMemoryPipeline().apply { failAlways = true }
        val first = processor(store, failing)

        assertEquals(ConversationArtifactSubmissionResult.Accepted, first.submit(ARTIFACT, METADATA))

        assertEquals(3, failing.calls)
        assertTrue(store.completedIds.isEmpty())
        assertEquals(
            listOf(ARTIFACT.conversationId),
            store.pending().map { it.artifact.conversationId }
        )

        val successPipeline = FakeConversationMemoryPipeline()
        val second = processor(store, successPipeline)
        second.start()

        assertEquals(1, successPipeline.calls)
        assertEquals(listOf(ARTIFACT.conversationId), store.completedIds)
        assertTrue(store.pending().isEmpty())
    }

    @Test
    fun duplicateConversationId_isRejected() {
        val store = FakeStore()
        val pipeline = FakeConversationMemoryPipeline()
        val processor = processor(store, pipeline)

        assertEquals(
            ConversationArtifactSubmissionResult.Accepted,
            processor.submit(ARTIFACT, METADATA)
        )
        assertEquals(
            ConversationArtifactSubmissionResult.DuplicateRejected,
            processor.submit(ARTIFACT, METADATA)
        )

        assertEquals(1, pipeline.calls)
        assertEquals(listOf(ARTIFACT.conversationId), store.completedIds)
    }

    @Test
    fun twoDistinctArtifacts_areBothAcceptedAndProcessed() {
        val store = FakeStore()
        val pipeline = FakeConversationMemoryPipeline()
        val processor = processor(store, pipeline)

        assertEquals(
            ConversationArtifactSubmissionResult.Accepted,
            processor.submit(ARTIFACT, METADATA)
        )
        assertEquals(
            ConversationArtifactSubmissionResult.Accepted,
            processor.submit(ARTIFACT_2, METADATA)
        )

        assertEquals(2, pipeline.calls)
        assertTrue(store.completedIds.containsAll(listOf(ARTIFACT.conversationId, ARTIFACT_2.conversationId)))
        assertTrue(store.pending().isEmpty())
    }

    @Test
    fun cancellation_isNotSwallowedAndDoesNotDeleteStagedCopy() {
        val store = FakeStore()
        val pipeline = FakeConversationMemoryPipeline().apply { cancel = true }
        val processor = processor(store, pipeline)
        val transitions = mutableListOf<ConversationMemoryStatus>()
        processor.onStatus = { transitions += it }

        val result = processor.submit(ARTIFACT, METADATA)

        assertEquals(ConversationArtifactSubmissionResult.Accepted, result)
        assertEquals(1, pipeline.calls)
        assertTrue(store.completedIds.isEmpty())
        assertEquals(
            listOf(ARTIFACT.conversationId),
            store.pending().map { it.artifact.conversationId }
        )
        assertTrue(transitions.none { it is ConversationMemoryStatus.Saved })
        assertTrue(transitions.none { it is ConversationMemoryStatus.Failed })
    }

    @Test
    fun replayOnStart_processesPendingArtifacts() {
        val store = FakeStore()
        assertTrue(store.stage(ARTIFACT, METADATA))
        val pipeline = FakeConversationMemoryPipeline()
        val processor = processor(store, pipeline)

        processor.start()

        assertEquals(1, pipeline.calls)
        assertEquals(listOf(ARTIFACT.conversationId), store.completedIds)
        assertTrue(store.pending().isEmpty())
    }

    @Test
    fun submit_withoutAnyObserver_stillProcessesAndCompletes() {
        val store = FakeStore()
        val pipeline = FakeConversationMemoryPipeline()
        val processor = processor(store, pipeline)

        val result = processor.submit(ARTIFACT, METADATA)

        assertEquals(ConversationArtifactSubmissionResult.Accepted, result)
        assertEquals(listOf(ARTIFACT.conversationId), store.completedIds)
        assertTrue(store.pending().isEmpty())
    }

    @Test
    fun stageFailure_returnsStageFailedAndIsRetryable() {
        val store = FakeStore().apply { failStage = true }
        val pipeline = FakeConversationMemoryPipeline()
        val processor = processor(store, pipeline)

        assertEquals(
            ConversationArtifactSubmissionResult.StageFailed,
            processor.submit(ARTIFACT, METADATA)
        )
        assertEquals(0, pipeline.calls)

        store.failStage = false
        assertEquals(
            ConversationArtifactSubmissionResult.Accepted,
            processor.submit(ARTIFACT, METADATA)
        )
        assertEquals(1, pipeline.calls)
        assertEquals(listOf(ARTIFACT.conversationId), store.completedIds)
    }

    @Test
    fun success_withReminderIntent_persistsReminderBeforeCompletingArtifact() {
        val store = FakeStore()
        val pipeline = FakeConversationMemoryPipeline()
        pipeline.events = store.events
        val reminders = FakeReminderRepository(store.events)
        val engine = FakeReminderEngine(REMINDER_SUCCESS)
        val processor = processor(store, pipeline, reminders, engine)

        processor.submit(ARTIFACT, METADATA)

        assertEquals(1, reminders.stored.size)
        assertEquals(listOf("stage", "process", "reminder-insert", "complete"), store.events)
        assertEquals(listOf(ARTIFACT.conversationId), store.completedIds)
        assertTrue(store.pending().isEmpty())
    }

    @Test
    fun success_withNoReminderIntent_persistsNoReminder() {
        val store = FakeStore()
        val pipeline = FakeConversationMemoryPipeline()
        val reminders = FakeReminderRepository(store.events)
        val processor = processor(store, pipeline, reminders)

        processor.submit(ARTIFACT, METADATA)

        assertTrue(reminders.stored.isEmpty())
        assertEquals(listOf(ARTIFACT.conversationId), store.completedIds)
    }

    @Test
    fun extractionFailure_stillCompletesArtifactAndReportsError() {
        val store = FakeStore()
        val pipeline = FakeConversationMemoryPipeline()
        val reminders = FakeReminderRepository(store.events)
        val engine = FakeReminderEngine(
            ReminderExtractionResult.Failure(
                ReminderExtractionException.InvalidTranscript("blank transcript")
            )
        )
        val processor = processor(store, pipeline, reminders, engine)
        val errors = mutableListOf<String>()
        processor.onReminderError = { errors += it }

        processor.submit(ARTIFACT, METADATA)

        assertTrue(reminders.stored.isEmpty())
        assertEquals(listOf(ARTIFACT.conversationId), store.completedIds)
        assertTrue(store.pending().isEmpty())
        assertEquals(listOf("blank transcript"), errors)
    }

    @Test
    fun reminderPersistenceFailure_doesNotBreakDurability() {
        val store = FakeStore()
        val pipeline = FakeConversationMemoryPipeline()
        val reminders = FakeReminderRepository(store.events).apply { failInsert = true }
        val engine = FakeReminderEngine(REMINDER_SUCCESS)
        val processor = processor(store, pipeline, reminders, engine)
        val errors = mutableListOf<String>()
        processor.onReminderError = { errors += it }
        val transitions = mutableListOf<ConversationMemoryStatus>()
        processor.onStatus = { transitions += it }

        processor.submit(ARTIFACT, METADATA)

        assertEquals(listOf(ARTIFACT.conversationId), store.completedIds)
        assertTrue(store.pending().isEmpty())
        assertTrue(errors.single().contains("Reminder persistence failed"))
        assertEquals(
            listOf(
                ConversationMemoryStatus.Processing,
                ConversationMemoryStatus.Saved("Memory saved"),
                ConversationMemoryStatus.Idle
            ),
            transitions
        )
    }

    @Test
    fun reminderPersistenceCancellation_propagatesAndKeepsStagedCopy() {
        val store = FakeStore()
        val pipeline = FakeConversationMemoryPipeline()
        val reminders = FakeReminderRepository(store.events).apply { cancelInsert = true }
        val engine = FakeReminderEngine(REMINDER_SUCCESS)
        val processor = processor(store, pipeline, reminders, engine)
        val transitions = mutableListOf<ConversationMemoryStatus>()
        processor.onStatus = { transitions += it }

        processor.submit(ARTIFACT, METADATA)

        assertTrue(store.completedIds.isEmpty())
        assertEquals(
            listOf(ARTIFACT.conversationId),
            store.pending().map { it.artifact.conversationId }
        )
        assertTrue(transitions.none { it is ConversationMemoryStatus.Saved })
    }

    @Test
    fun replayOfAlreadyRemindedArtifact_doesNotInsertDuplicate() {
        val store = FakeStore()
        val draft = (REMINDER_SUCCESS as ReminderExtractionResult.Success).draft
        val reminders = FakeReminderRepository(store.events).apply {
            stored[ReminderMapper.toEntity(draft, ARTIFACT.conversationId).reminderId] =
                ReminderMapper.toEntity(draft, ARTIFACT.conversationId)
        }
        assertTrue(store.stage(ARTIFACT, METADATA))
        val engine = FakeReminderEngine(REMINDER_SUCCESS)
        val processor = processor(store, FakeConversationMemoryPipeline(), reminders, engine)

        processor.start()

        assertEquals(1, reminders.stored.size)
        assertEquals(listOf(ARTIFACT.conversationId), store.completedIds)
        assertTrue(store.pending().isEmpty())
    }

    private class FakeStore : ConversationArtifactDurabilityStore {
        val events = mutableListOf<String>()
        val staged = mutableMapOf<String, StagedConversationArtifact>()
        val completedIds = mutableListOf<String>()
        var failStage = false

        override fun stage(artifact: ConversationArtifact, metadata: MemoryBuildMetadata): Boolean {
            events += "stage"
            if (failStage) return false
            staged[artifact.conversationId] = StagedConversationArtifact(artifact, metadata)
            return true
        }

        override fun pending(): List<StagedConversationArtifact> = staged.values.toList()

        override fun complete(conversationId: String) {
            events += "complete"
            completedIds += conversationId
            staged.remove(conversationId)
        }
    }

    private class FakeConversationMemoryPipeline : ConversationMemoryPipeline {
        var events: MutableList<String> = mutableListOf()
        var calls = 0
        var failFor = 0
        var failAlways = false
        var cancel = false

        override suspend fun process(
            artifact: ConversationArtifact,
            metadata: MemoryBuildMetadata
        ): ConversationMemoryPipelineResult {
            calls++
            events += "process"
            if (cancel) throw CancellationException("worker cancelled")
            if (failAlways || calls <= failFor) {
                throw ConversationMemoryPipelineException(
                    ConversationMemoryPipelineException.Stage.SUMMARIZATION,
                    "model unavailable"
                )
            }
            return SUCCESS_RESULT
        }
    }

    private class FakeReminderEngine(
        var result: ReminderExtractionResult
    ) : ReminderEngine {
        var calls = 0
        override fun extractReminder(
            transcript: String,
            anchorDate: LocalDate
        ): ReminderExtractionResult {
            calls++
            return result
        }
    }

    private class FakeReminderRepository(
        val events: MutableList<String>
    ) : ReminderRepository {
        val stored = mutableMapOf<String, ReminderEntity>()
        var failInsert = false
        var cancelInsert = false

        override fun observeAll(): Flow<List<ReminderEntity>> =
            flowOf(stored.values.sortedBy { it.reminderTime })

        override suspend fun getById(reminderId: String): ReminderEntity? = stored[reminderId]

        override suspend fun insert(reminder: ReminderEntity): Long {
            if (cancelInsert) throw CancellationException("reminder cancelled")
            if (failInsert) throw IllegalStateException("database unavailable")
            events += "reminder-insert"
            stored[reminder.reminderId] = reminder
            return 1L
        }

        override suspend fun update(reminder: ReminderEntity) {
            stored[reminder.reminderId] = reminder
        }

        override suspend fun delete(reminder: ReminderEntity) {
            stored.remove(reminder.reminderId)
        }
    }

    private companion object {
        val ARTIFACT = ConversationArtifact(
            conversationId = "conv-1",
            startTime = 1_000L,
            endTime = 2_000L,
            durationMillis = 950L,
            fullTranscript = "We had lunch with Mary at the seaside garden.",
            partialTranscriptHistory = listOf("We had lunch"),
            language = ConversationLanguage.ENGLISH,
            metadata = ConversationMetadata(title = "Lunch", speaker = "Mary")
        )

        val ARTIFACT_2 = ARTIFACT.copy(conversationId = "conv-2")

        val METADATA = MemoryBuildMetadata(
            personId = "person-1",
            location = "Garden",
            importanceScore = 0.5f,
            sourceType = SourceType.CONVERSATION,
            isPositiveMemory = null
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

        val REMINDER_SUCCESS: ReminderExtractionResult = ReminderExtractionResult.Success(
            ReminderDraft(
                title = "Take medicine",
                description = null,
                scheduledTime = LocalDateTime.of(2026, 8, 11, 21, 0)
            )
        )
    }
}
