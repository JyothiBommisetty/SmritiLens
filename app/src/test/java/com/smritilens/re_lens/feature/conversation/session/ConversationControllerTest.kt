package com.smritilens.re_lens.feature.conversation.session

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata
import com.smritilens.re_lens.core.speech.SpeechTranscript
import com.smritilens.re_lens.feature.conversation.durability.ConversationArtifactDurabilityCoordinator
import com.smritilens.re_lens.feature.conversation.durability.ConversationArtifactSubmissionResult
import com.smritilens.re_lens.feature.conversation.durability.ConversationMemoryStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationControllerTest {

    private fun controller(
        session: ConversationSession,
        durability: ConversationArtifactDurabilityCoordinator = FakeDurability()
    ): ConversationController =
        ConversationController(session, durability).apply { flowContext = Dispatchers.Unconfined }

    private fun transcript(text: String, isPartial: Boolean) =
        SpeechTranscript(text = text, isPartial = isPartial, confidence = null, timestamp = 1L)

    @Test
    fun commands_delegateToSession() {
        val session = FakeSession()
        val controller = ConversationController(session, FakeDurability())

        controller.start()
        controller.pause()
        controller.resume()
        controller.stop()

        assertEquals(1, session.startCalls)
        assertEquals(1, session.pauseCalls)
        assertEquals(1, session.resumeCalls)
        assertEquals(1, session.stopCalls)
    }

    @Test
    fun startFailure_surfacesErrorMessage() {
        val session = FakeSession().apply { failStart = true }
        val controller = ConversationController(session, FakeDurability())

        controller.start()

        assertEquals("Microphone permission is required.", controller.errorMessage.value)

        controller.clearError()
        assertNull(controller.errorMessage.value)
    }

    @Test
    fun stateAndElapsed_passThroughFromSession() {
        val session = FakeSession()
        val controller = ConversationController(session, FakeDurability())
        session.stateFlow.value = ConversationState.PAUSED
        session.elapsedFlow.value = 1_250L

        assertEquals(ConversationState.PAUSED, controller.state.value)
        assertEquals(1_250L, controller.elapsedMillis.value)
    }

    @Test
    fun completedSession_submitsArtifactWithTranscript() = runBlocking {
        val session = EmittingFakeSession()
        val durability = FakeDurability()
        val controller = controller(session, durability)

        controller.start()
        session.emit(ConversationEvent.SessionStarted)
        session.emitTranscript(transcript("hello", isPartial = true))
        session.emitTranscript(transcript("hello world", isPartial = false))
        session.elapsedFlow.value = 5_000L
        session.emit(ConversationEvent.SessionStopped)

        assertEquals(1, durability.submissions.size)
        val artifact = durability.submissions.single().first
        assertEquals("hello world", artifact.fullTranscript)
        assertEquals(listOf("hello"), artifact.partialTranscriptHistory)
        assertEquals(5_000L, artifact.durationMillis)
        assertTrue(artifact.conversationId.isNotBlank())
    }

    @Test
    fun errorSession_stillSubmitsCompletedArtifact() = runBlocking {
        val session = EmittingFakeSession()
        val durability = FakeDurability()
        val controller = controller(session, durability)

        controller.start()
        session.emit(ConversationEvent.SessionStarted)
        session.emitTranscript(transcript("did you", isPartial = true))
        session.emitTranscript(transcript("did you take your medicine", isPartial = true))
        session.elapsedFlow.value = 3_000L
        session.emit(
            ConversationEvent.Error(
                ConversationException(
                    ConversationException.Type.RECOGNITION_UNAVAILABLE,
                    "No Vosk model bundled."
                )
            )
        )

        assertEquals(1, durability.submissions.size)
        val artifact = durability.submissions.single().first
        assertEquals("", artifact.fullTranscript)
        assertEquals(
            listOf("did you", "did you take your medicine"),
            artifact.partialTranscriptHistory
        )
        assertEquals(3_000L, artifact.durationMillis)
        assertEquals("No Vosk model bundled.", controller.errorMessage.value)
    }

    @Test
    fun noSessionStarted_submitsNothing() = runBlocking {
        val session = EmittingFakeSession()
        val durability = FakeDurability()
        val controller = controller(session, durability)

        controller.start()
        session.emit(ConversationEvent.SessionStopped)

        assertTrue(durability.submissions.isEmpty())
    }

    @Test
    fun multipleSessions_submitOneArtifactEach() = runBlocking {
        val session = EmittingFakeSession()
        val durability = FakeDurability()
        val controller = controller(session, durability)

        controller.start()
        session.emit(ConversationEvent.SessionStarted)
        session.emitTranscript(transcript("first", isPartial = false))
        session.elapsedFlow.value = 1_000L
        session.emit(ConversationEvent.SessionStopped)

        session.emit(ConversationEvent.SessionStarted)
        session.emitTranscript(transcript("second", isPartial = false))
        session.elapsedFlow.value = 2_000L
        session.emit(ConversationEvent.SessionStopped)

        assertEquals(2, durability.submissions.size)
        assertEquals("first", durability.submissions[0].first.fullTranscript)
        assertEquals("second", durability.submissions[1].first.fullTranscript)
        assertTrue(
            durability.submissions[0].first.conversationId !=
                durability.submissions[1].first.conversationId
        )
    }

    @Test
    fun stageFailed_surfacesErrorMessage() = runBlocking {
        val session = EmittingFakeSession()
        val durability = FakeDurability().apply {
            result = ConversationArtifactSubmissionResult.StageFailed
        }
        val controller = controller(session, durability)

        controller.start()
        session.emit(ConversationEvent.SessionStarted)
        session.emitTranscript(transcript("hello", isPartial = false))
        session.emit(ConversationEvent.SessionStopped)

        assertEquals(1, durability.submissions.size)
        assertEquals("The conversation could not be saved.", controller.errorMessage.value)
    }

    @Test
    fun duplicateRejected_doesNotSurfaceError() = runBlocking {
        val session = EmittingFakeSession()
        val durability = FakeDurability().apply {
            result = ConversationArtifactSubmissionResult.DuplicateRejected
        }
        val controller = controller(session, durability)

        controller.start()
        session.emit(ConversationEvent.SessionStarted)
        session.emitTranscript(transcript("hello", isPartial = false))
        session.emit(ConversationEvent.SessionStopped)

        assertEquals(1, durability.submissions.size)
        assertNull(controller.errorMessage.value)
    }

    @Test
    fun pendingMetadata_isStampedOnSubmittedArtifact() = runBlocking {
        val session = EmittingFakeSession()
        val durability = FakeDurability()
        val controller = controller(session, durability)
        val metadata = MemoryBuildMetadata(personId = "person-1")

        controller.setPendingMemoryMetadata(metadata)
        controller.start()
        session.emit(ConversationEvent.SessionStarted)
        session.emitTranscript(transcript("hello", isPartial = false))
        session.emit(ConversationEvent.SessionStopped)

        assertEquals(metadata, durability.submissions.single().second)
    }

    private class FakeSession : ConversationSession {
        val stateFlow = MutableStateFlow(ConversationState.IDLE)
        val elapsedFlow = MutableStateFlow(0L)

        override val state: StateFlow<ConversationState> = stateFlow
        override val elapsedMillis: StateFlow<Long> = elapsedFlow
        override val transcripts: Flow<SpeechTranscript> = emptyFlow()
        override val events: Flow<ConversationEvent> = emptyFlow()

        var startCalls = 0
        var pauseCalls = 0
        var resumeCalls = 0
        var stopCalls = 0
        var failStart = false

        override fun start() {
            if (failStart) {
                throw ConversationException(
                    ConversationException.Type.PERMISSION_NOT_GRANTED,
                    "Microphone permission is required."
                )
            }
            startCalls++
            stateFlow.value = ConversationState.RECORDING
        }

        override fun pause() {
            pauseCalls++
            stateFlow.value = ConversationState.PAUSED
        }

        override fun resume() {
            resumeCalls++
            stateFlow.value = ConversationState.RECORDING
        }

        override fun stop() {
            stopCalls++
            stateFlow.value = ConversationState.STOPPED
        }
    }

    private class EmittingFakeSession : ConversationSession {
        val stateFlow = MutableStateFlow(ConversationState.IDLE)
        val elapsedFlow = MutableStateFlow(0L)
        private val _events = MutableSharedFlow<ConversationEvent>()
        private val _transcripts = MutableSharedFlow<SpeechTranscript>()

        override val state: StateFlow<ConversationState> = stateFlow
        override val elapsedMillis: StateFlow<Long> = elapsedFlow
        override val events: Flow<ConversationEvent> = _events
        override val transcripts: Flow<SpeechTranscript> = _transcripts

        suspend fun emit(event: ConversationEvent) {
            _events.emit(event)
        }

        suspend fun emitTranscript(transcript: SpeechTranscript) {
            _transcripts.emit(transcript)
        }

        override fun start() {
            stateFlow.value = ConversationState.RECORDING
        }

        override fun pause() {
            stateFlow.value = ConversationState.PAUSED
        }

        override fun resume() {
            stateFlow.value = ConversationState.RECORDING
        }

        override fun stop() {
            stateFlow.value = ConversationState.STOPPED
        }
    }

    private class FakeDurability : ConversationArtifactDurabilityCoordinator {
        val submissions = mutableListOf<Pair<ConversationArtifact, MemoryBuildMetadata>>()
        var result: ConversationArtifactSubmissionResult =
            ConversationArtifactSubmissionResult.Accepted
        private val _status =
            MutableStateFlow<ConversationMemoryStatus>(ConversationMemoryStatus.Idle)

        override val status: StateFlow<ConversationMemoryStatus> = _status.asStateFlow()

        override fun start() = Unit

        override fun submit(
            artifact: ConversationArtifact,
            metadata: MemoryBuildMetadata
        ): ConversationArtifactSubmissionResult {
            submissions += artifact to metadata
            return result
        }
    }
}
