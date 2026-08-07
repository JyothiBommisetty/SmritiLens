package com.smritilens.re_lens.feature.conversation.audio

import com.smritilens.re_lens.core.audio.PCMChunk
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Operational status of the [AudioRecorder]. This is the recorder's own state;
 * the UI derives its [AudioCaptureState] from it plus permission.
 */
enum class RecorderStatus {
    /** No active capture; the microphone is released. */
    IDLE,

    /** Actively reading PCM frames from the microphone. */
    RECORDING,

    /** Capture is suspended on an open [android.media.AudioRecord]. */
    PAUSED
}

/**
 * Owns the microphone lifecycle for a single recording session.
 *
 * The recorder emits fixed-length [PCMChunk]s on [audioStream] while it is
 * [RecorderStatus.RECORDING]. It performs no speech recognition and produces
 * no transcript; downstream consumers (e.g. a future Vosk recognizer) subscribe
 * to [audioStream] directly.
 */
interface AudioRecorder {

    /**
     * Cold-ish stream of PCM chunks emitted while recording. Chunks may be
     * dropped if a consumer is slower than real time.
     */
    val audioStream: Flow<PCMChunk>

    /** Current operational status. */
    val status: StateFlow<RecorderStatus>

    /**
     * Begins a new recording session. Requires the microphone permission and
     * the recorder to be [RecorderStatus.IDLE].
     *
     * @throws AudioCaptureException if the permission is missing
     *   ([AudioCaptureException.Type.PERMISSION_NOT_GRANTED]), the recorder is
     *   already active ([AudioCaptureException.Type.INVALID_STATE]), audio
     *   focus was denied ([AudioCaptureException.Type.AUDIO_FOCUS_DENIED]), or
     *   the microphone could not be opened
     *   ([AudioCaptureException.Type.INITIALIZATION_FAILURE]).
     */
    fun start()

    /** Pauses capture, keeping the microphone open. */
    fun pause()

    /** Resumes a paused capture. */
    fun resume()

    /**
     * Ends the recording and releases the microphone and audio focus.
     * Idempotent; safe to call when already stopped.
     */
    fun stop()
}
