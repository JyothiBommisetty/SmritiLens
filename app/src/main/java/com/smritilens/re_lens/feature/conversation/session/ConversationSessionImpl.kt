package com.smritilens.re_lens.feature.conversation.session

import android.os.SystemClock
import com.smritilens.re_lens.core.speech.SpeechRecognitionEngine
import com.smritilens.re_lens.core.speech.SpeechRecognitionException
import com.smritilens.re_lens.core.speech.SpeechRecognitionResult
import com.smritilens.re_lens.core.speech.SpeechTranscript
import com.smritilens.re_lens.feature.conversation.audio.AudioCaptureException
import com.smritilens.re_lens.feature.conversation.audio.AudioRecorder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * [AudioRecorder]-backed [ConversationSession] that streams captured PCM into a
 * [SpeechRecognitionEngine].
 *
 * ## Coroutine ownership
 * Every session creates its own [CoroutineScope] (a [SupervisorJob] over
 * [sessionContext]); [stop] and mid-session recognition failures cancel that
 * scope, which tears down the recognition collection and the duration ticker
 * together. The microphone is always released through [AudioRecorder.stop] on
 * every exit path, so no resource outlives the session.
 *
 * ## Flow ownership
 * The recorder's PCM stream is process-wide ([AudioRecorder.audioStream], a
 * hot [MutableSharedFlow]); the session subscribes to it via one
 * `engine.recognize(...)` collection per session. Pausing the recorder stops
 * chunk production, which suspends recognition without ending it; [transcripts]
 * and [events] are hot flows that never complete.
 */
@Singleton
class ConversationSessionImpl @Inject constructor(
    private val recorder: AudioRecorder,
    private val engine: SpeechRecognitionEngine
) : ConversationSession {

    private val _state = MutableStateFlow(ConversationState.IDLE)
    override val state: StateFlow<ConversationState> = _state.asStateFlow()

    private val _elapsedMillis = MutableStateFlow(0L)
    override val elapsedMillis: StateFlow<Long> = _elapsedMillis.asStateFlow()

    private val _transcripts = MutableSharedFlow<SpeechTranscript>(
        replay = 0,
        extraBufferCapacity = 64,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val transcripts: Flow<SpeechTranscript> = _transcripts.asSharedFlow()

    private val _events = MutableSharedFlow<ConversationEvent>(
        replay = 0,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    override val events: Flow<ConversationEvent> = _events.asSharedFlow()

    /** Test seam: dispatcher on which the session's coroutines run. */
    internal var sessionContext: CoroutineContext = Dispatchers.Default

    /** Test seam: monotonic clock backing the elapsed-duration readout. */
    internal var monotonicMillis: () -> Long = { SystemClock.elapsedRealtime() }

    private var sessionScope: CoroutineScope? = null
    private var tickerJob: Job? = null

    private var sessionStartedAt = 0L
    private var accumulatedElapsed = 0L
    private var isTicking = false

    override fun start() {
        if (_state.value == ConversationState.RECORDING || _state.value == ConversationState.PAUSED) {
            throw ConversationException(
                ConversationException.Type.INVALID_STATE,
                "A conversation is already in progress."
            )
        }
        cancelScope()
        try {
            recorder.start()
        } catch (e: AudioCaptureException) {
            _state.value = ConversationState.IDLE
            throw e.toConversationException()
        }
        val scope = CoroutineScope(SupervisorJob() + sessionContext)
        sessionScope = scope
        _state.value = ConversationState.RECORDING
        resetElapsed()
        _events.tryEmit(ConversationEvent.SessionStarted)
        startTicker(scope)
        scope.launch {
            engine.recognize(recorder.audioStream).collect { result ->
                when (result) {
                    is SpeechRecognitionResult.Partial -> _transcripts.tryEmit(result.transcript)
                    is SpeechRecognitionResult.Final -> _transcripts.tryEmit(result.transcript)
                    is SpeechRecognitionResult.Error -> {
                        handleRecognitionError(result.error)
                        return@collect
                    }
                }
            }
        }
    }

    override fun pause() {
        if (_state.value != ConversationState.RECORDING) {
            throw ConversationException(
                ConversationException.Type.INVALID_STATE,
                "Only a recording session can be paused."
            )
        }
        try {
            recorder.pause()
        } catch (e: AudioCaptureException) {
            throw e.toConversationException()
        }
        _state.value = ConversationState.PAUSED
        freezeElapsed()
        _events.tryEmit(ConversationEvent.SessionPaused)
    }

    override fun resume() {
        if (_state.value != ConversationState.PAUSED) {
            throw ConversationException(
                ConversationException.Type.INVALID_STATE,
                "Only a paused session can be resumed."
            )
        }
        try {
            recorder.resume()
        } catch (e: AudioCaptureException) {
            throw e.toConversationException()
        }
        _state.value = ConversationState.RECORDING
        restartTicker()
        _events.tryEmit(ConversationEvent.SessionResumed)
    }

    override fun stop() {
        val current = _state.value
        if (current == ConversationState.IDLE || current == ConversationState.STOPPED) return
        recorder.stop()
        freezeElapsed()
        cancelScope()
        _state.value = ConversationState.STOPPED
        _events.tryEmit(ConversationEvent.SessionStopped)
    }

    /**
     * A recognition failure is fatal to the session: the engine's stream has
     * completed, so continuing to record would produce no transcripts. The
     * microphone is released and the session collapses to [ConversationState.STOPPED].
     */
    private fun handleRecognitionError(error: SpeechRecognitionException) {
        recorder.stop()
        _state.value = ConversationState.STOPPED
        freezeElapsed()
        _events.tryEmit(ConversationEvent.Error(error.toConversationException()))
    }

    private fun startTicker(scope: CoroutineScope) {
        sessionStartedAt = monotonicMillis()
        accumulatedElapsed = 0L
        isTicking = true
        _elapsedMillis.value = 0L
        tickerJob = scope.launch {
            while (isActive) {
                _elapsedMillis.value = accumulatedElapsed + (monotonicMillis() - sessionStartedAt)
                delay(TICK_INTERVAL_MILLIS)
            }
        }
    }

    private fun restartTicker() {
        sessionStartedAt = monotonicMillis()
        isTicking = true
        tickerJob = sessionScope?.launch {
            while (isActive) {
                _elapsedMillis.value = accumulatedElapsed + (monotonicMillis() - sessionStartedAt)
                delay(TICK_INTERVAL_MILLIS)
            }
        }
    }

    private fun freezeElapsed() {
        if (isTicking) {
            tickerJob?.cancel()
            tickerJob = null
            _elapsedMillis.value = accumulatedElapsed + (monotonicMillis() - sessionStartedAt)
            accumulatedElapsed = _elapsedMillis.value
            isTicking = false
        }
    }

    private fun resetElapsed() {
        accumulatedElapsed = 0L
        isTicking = false
        _elapsedMillis.value = 0L
    }

    private fun cancelScope() {
        sessionScope?.cancel()
        sessionScope = null
        tickerJob = null
        isTicking = false
    }

    private fun AudioCaptureException.toConversationException() = ConversationException(
        type = when (type) {
            AudioCaptureException.Type.PERMISSION_NOT_GRANTED -> ConversationException.Type.PERMISSION_NOT_GRANTED
            AudioCaptureException.Type.AUDIO_FOCUS_DENIED -> ConversationException.Type.AUDIO_FOCUS_DENIED
            AudioCaptureException.Type.INITIALIZATION_FAILURE -> ConversationException.Type.INITIALIZATION_FAILURE
            AudioCaptureException.Type.INVALID_STATE -> ConversationException.Type.INVALID_STATE
            AudioCaptureException.Type.READ_FAILURE -> ConversationException.Type.READ_FAILURE
        },
        message = message,
        cause = cause
    )

    private fun SpeechRecognitionException.toConversationException() = ConversationException(
        type = when (type) {
            SpeechRecognitionException.Type.MODEL_NOT_AVAILABLE,
            SpeechRecognitionException.Type.MODEL_LOAD_FAILURE ->
                ConversationException.Type.RECOGNITION_UNAVAILABLE

            SpeechRecognitionException.Type.INFERENCE_FAILURE ->
                ConversationException.Type.RECOGNITION_FAILURE
        },
        message = message,
        cause = cause
    )

    private companion object {
        const val TICK_INTERVAL_MILLIS = 100L
    }
}
