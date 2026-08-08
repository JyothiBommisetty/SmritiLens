package com.smritilens.re_lens.feature.conversation.session

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.speech.SpeechTranscript
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationControllerTest {

    private fun controller(session: ConversationSession): ConversationController =
        ConversationController(session).apply { flowContext = Dispatchers.Unconfined }

    private fun transcript(text: String, isPartial: Boolean) =
        SpeechTranscript(text = text, isPartial = isPartial, confidence = null, timestamp = 1L)

    @Test
    fun commands_delegateToSession() {
        val session = FakeSession()
        val controller = ConversationController(session)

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
        val controller = ConversationController(session)

        controller.start()

        assertEquals("Microphone permission is required.", controller.errorMessage.value)

        controller.clearError()
        assertNull(controller.errorMessage.value)
    }

    @Test
    fun stateAndElapsed_passThroughFromSession() {
        val session = FakeSession()
        val controller = ConversationController(session)
        session.stateFlow.value = ConversationState.PAUSED
        session.elapsedFlow.value = 1_250L

        assertEquals(ConversationState.PAUSED, controller.state.value)
        assertEquals(1_250L, controller.elapsedMillis.value)
    }

    @Test
    fun completedSession_emitsArtifactWithTranscript() = runBlocking {
        val session = EmittingFakeSession()
        val controller = controller(session)
        val received = mutableListOf<ConversationArtifact>()
        val collector = launch(Dispatchers.Unconfined) { controller.artifacts.collect { received += it } }

        controller.start()
        session.emit(ConversationEvent.SessionStarted)
        session.emitTranscript(transcript("hello", isPartial = true))
        session.emitTranscript(transcript("hello world", isPartial = false))
        session.elapsedFlow.value = 5_000L
        session.emit(ConversationEvent.SessionStopped)

        assertEquals(1, received.size)
        assertEquals("hello world", received[0].fullTranscript)
        assertEquals(listOf("hello"), received[0].partialTranscriptHistory)
        assertEquals(5_000L, received[0].durationMillis)
        assertTrue(received[0].conversationId.isNotBlank())

        collector.cancel()
    }

    @Test
    fun errorSession_stillEmitsCompletedArtifact() = runBlocking {
        val session = EmittingFakeSession()
        val controller = controller(session)
        val received = mutableListOf<ConversationArtifact>()
        val collector = launch(Dispatchers.Unconfined) { controller.artifacts.collect { received += it } }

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

        assertEquals(1, received.size)
        assertEquals("", received[0].fullTranscript)
        assertEquals(
            listOf("did you", "did you take your medicine"),
            received[0].partialTranscriptHistory
        )
        assertEquals(3_000L, received[0].durationMillis)

        collector.cancel()
    }

    @Test
    fun noSessionStarted_emitsNoArtifact() = runBlocking {
        val session = EmittingFakeSession()
        val controller = controller(session)
        val received = mutableListOf<ConversationArtifact>()
        val collector = launch(Dispatchers.Unconfined) { controller.artifacts.collect { received += it } }

        controller.start()
        session.emit(ConversationEvent.SessionStopped)

        assertTrue(received.isEmpty())

        collector.cancel()
    }

    @Test
    fun multipleSessions_emitOneArtifactEach() = runBlocking {
        val session = EmittingFakeSession()
        val controller = controller(session)
        val received = mutableListOf<ConversationArtifact>()
        val collector = launch(Dispatchers.Unconfined) { controller.artifacts.collect { received += it } }

        controller.start()
        session.emit(ConversationEvent.SessionStarted)
        session.emitTranscript(transcript("first", isPartial = false))
        session.elapsedFlow.value = 1_000L
        session.emit(ConversationEvent.SessionStopped)

        session.emit(ConversationEvent.SessionStarted)
        session.emitTranscript(transcript("second", isPartial = false))
        session.elapsedFlow.value = 2_000L
        session.emit(ConversationEvent.SessionStopped)

        assertEquals(2, received.size)
        assertEquals("first", received[0].fullTranscript)
        assertEquals("second", received[1].fullTranscript)
        assertTrue(received[0].conversationId != received[1].conversationId)

        collector.cancel()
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
}
