package com.smritilens.re_lens.feature.conversation.session

import com.smritilens.re_lens.core.audio.PCMChunk
import com.smritilens.re_lens.core.speech.SpeechRecognitionEngine
import com.smritilens.re_lens.core.speech.SpeechRecognitionException
import com.smritilens.re_lens.core.speech.SpeechRecognitionResult
import com.smritilens.re_lens.core.speech.SpeechTranscript
import com.smritilens.re_lens.feature.conversation.audio.AudioCaptureException
import com.smritilens.re_lens.feature.conversation.audio.AudioRecorder
import com.smritilens.re_lens.feature.conversation.audio.RecorderStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationSessionImplTest {

    private fun session(
        recorder: AudioRecorder = FakeRecorder(),
        engine: SpeechRecognitionEngine = FakeEngine(emptyList())
    ): ConversationSessionImpl =
        ConversationSessionImpl(recorder, engine).apply {
            sessionContext = Dispatchers.Unconfined
            monotonicMillis = { 0L }
        }

    private fun transcript(text: String, isPartial: Boolean) =
        SpeechTranscript(text = text, isPartial = isPartial, confidence = null, timestamp = 1L)

    @Test
    fun start_startsRecorderAndTransitionsToRecording() {
        val recorder = FakeRecorder()
        val session = session(recorder)

        session.start()

        assertEquals(1, recorder.startCalls)
        assertEquals(ConversationState.RECORDING, session.state.value)

        session.stop()

        assertEquals(1, recorder.stopCalls)
        assertEquals(ConversationState.STOPPED, session.state.value)
    }

    @Test
    fun pauseResume_transitionsStateAndControlsRecorder() {
        val recorder = FakeRecorder()
        val session = session(recorder)

        session.start()
        session.pause()
        assertEquals(ConversationState.PAUSED, session.state.value)
        assertEquals(1, recorder.pauseCalls)

        session.resume()
        assertEquals(ConversationState.RECORDING, session.state.value)
        assertEquals(1, recorder.resumeCalls)

        session.stop()
        assertEquals(ConversationState.STOPPED, session.state.value)
    }

    @Test
    fun pause_whenNotRecording_throwsTypedError() {
        val session = session()

        val exception = assertThrows(ConversationException::class.java) { session.pause() }

        assertEquals(ConversationException.Type.INVALID_STATE, exception.type)
    }

    @Test
    fun start_whenRecorderFails_throwsTypedErrorAndStaysIdle() {
        val recorder = FakeRecorder().apply { failStart = true }
        val session = session(recorder)

        val exception = assertThrows(ConversationException::class.java) { session.start() }

        assertEquals(ConversationException.Type.PERMISSION_NOT_GRANTED, exception.type)
        assertEquals(ConversationState.IDLE, session.state.value)
        assertEquals(0, recorder.stopCalls)
    }

    @Test
    fun stop_whenIdle_isNoOp() {
        val recorder = FakeRecorder()
        val session = session(recorder)

        session.stop()

        assertEquals(0, recorder.stopCalls)
        assertEquals(ConversationState.IDLE, session.state.value)
    }

    @Test
    fun partialAndFinalTranscripts_areForwarded() = runBlocking {
        val engine = FakeEngine(
            listOf(
                SpeechRecognitionResult.Partial(transcript("hello", isPartial = true)),
                SpeechRecognitionResult.Final(transcript("hello world", isPartial = false))
            )
        )
        val session = session(engine = engine)
        val received = mutableListOf<SpeechTranscript>()
        val collector = launch(Dispatchers.Unconfined) { session.transcripts.collect { received += it } }

        session.start()

        assertEquals(listOf("hello", "hello world"), received.map { it.text })
        assertTrue(received[0].isPartial)
        assertTrue(!received[1].isPartial)

        collector.cancel()
        session.stop()
    }

    @Test
    fun recognitionError_stopsSessionAndEmitsTypedEvent() = runBlocking {
        val recorder = FakeRecorder()
        val engine = FakeEngine(
            listOf(
                SpeechRecognitionResult.Error(
                    SpeechRecognitionException(
                        SpeechRecognitionException.Type.MODEL_NOT_AVAILABLE,
                        "No Vosk model bundled."
                    )
                )
            )
        )
        val session = session(recorder, engine)
        val events = mutableListOf<ConversationEvent>()
        val collector = launch(Dispatchers.Unconfined) { session.events.collect { events += it } }

        session.start()

        assertEquals(ConversationState.STOPPED, session.state.value)
        assertEquals(1, recorder.stopCalls)
        val error = events.filterIsInstance<ConversationEvent.Error>().single()
        assertEquals(ConversationException.Type.RECOGNITION_UNAVAILABLE, error.error.type)

        collector.cancel()
    }

    @Test
    fun elapsedMillis_tracksAndFreezesAcrossPause() = runBlocking {
        var now = 1_000L
        val session = session().apply { monotonicMillis = { now } }

        session.start()
        now += 500L
        delay(150)
        assertTrue("Elapsed should track the clock while recording.", session.elapsedMillis.value >= 500L)

        session.pause()
        val frozen = session.elapsedMillis.value
        now += 10_000L
        delay(150)
        assertEquals("Elapsed must freeze while paused.", frozen, session.elapsedMillis.value)

        session.resume()
        now += 250L
        delay(150)
        assertEquals(frozen + 250L, session.elapsedMillis.value)

        session.stop()
    }

    private class FakeRecorder : AudioRecorder {
        val statusFlow = MutableStateFlow(RecorderStatus.IDLE)
        override val status: StateFlow<RecorderStatus> = statusFlow
        override val audioStream: Flow<PCMChunk> = emptyFlow()

        var startCalls = 0
        var stopCalls = 0
        var pauseCalls = 0
        var resumeCalls = 0
        var failStart = false

        override fun start() {
            if (failStart) {
                throw AudioCaptureException(
                    AudioCaptureException.Type.PERMISSION_NOT_GRANTED,
                    "Microphone permission is required."
                )
            }
            startCalls++
            statusFlow.value = RecorderStatus.RECORDING
        }

        override fun pause() {
            pauseCalls++
            statusFlow.value = RecorderStatus.PAUSED
        }

        override fun resume() {
            resumeCalls++
            statusFlow.value = RecorderStatus.RECORDING
        }

        override fun stop() {
            stopCalls++
            statusFlow.value = RecorderStatus.IDLE
        }
    }

    private class FakeEngine(
        private val results: List<SpeechRecognitionResult>
    ) : SpeechRecognitionEngine {
        override fun recognize(audio: Flow<PCMChunk>): Flow<SpeechRecognitionResult> =
            flowOf(*results.toTypedArray())
    }
}
