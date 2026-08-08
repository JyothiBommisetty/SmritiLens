package com.smritilens.re_lens.feature.conversation.session

import com.smritilens.re_lens.core.speech.SpeechTranscript
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConversationControllerTest {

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
}
