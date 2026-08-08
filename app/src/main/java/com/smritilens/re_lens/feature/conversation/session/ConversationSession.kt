package com.smritilens.re_lens.feature.conversation.session

import com.smritilens.re_lens.core.speech.SpeechTranscript
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Coordinates one conversation session: capture ([AudioRecorder]) wired to
 * speech recognition ([SpeechRecognitionEngine]).
 *
 * The session owns the microphone while active, streams every recognized
 * transcript ([SpeechRecognitionResult.Partial] hypotheses and
 * [SpeechRecognitionResult.Final] segments) onto [transcripts], and reports its
 * lifecycle through [state], [elapsedMillis] and [events]. It performs no
 * summarization, no keyword extraction and no persistence.
 *
 * Commands ([start], [pause], [resume], [stop]) are synchronous and may throw a
 * typed [ConversationException] (e.g. microphone permission missing, invalid
 * state). All heavy work — recording, recognition, the duration ticker — runs
 * off the caller's thread.
 */
interface ConversationSession {

    /** Current operational state. */
    val state: StateFlow<ConversationState>

    /** Monotonic elapsed recording time in milliseconds. */
    val elapsedMillis: StateFlow<Long>

    /** Hot stream of recognized transcripts (partial hypotheses and finals). */
    val transcripts: Flow<SpeechTranscript>

    /** Hot stream of lifecycle and failure events. */
    val events: Flow<ConversationEvent>

    /**
     * Begins a new session: opens the microphone and starts streaming audio
     * into the recognizer.
     *
     * @throws ConversationException if the state is not [ConversationState.IDLE]
     *   or [ConversationState.STOPPED], or the microphone could not be started.
     */
    fun start()

    /**
     * Suspends capture and recognition. The microphone stays open.
     *
     * @throws ConversationException if the session is not
     *   [ConversationState.RECORDING].
     */
    fun pause()

    /**
     * Resumes a paused session.
     *
     * @throws ConversationException if the session is not
     *   [ConversationState.PAUSED].
     */
    fun resume()

    /**
     * Ends the session, releases the microphone and terminates recognition.
     * Idempotent; safe to call when already stopped or idle.
     */
    fun stop()
}
