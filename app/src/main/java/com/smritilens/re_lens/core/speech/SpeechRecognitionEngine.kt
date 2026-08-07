package com.smritilens.re_lens.core.speech

import com.smritilens.re_lens.core.audio.PCMChunk
import kotlinx.coroutines.flow.Flow

/**
 * Converts a stream of raw PCM audio into text.
 *
 * The engine subscribes to a [Flow] of [PCMChunk]s (the format produced by the
 * audio capture pipeline) and re-emits them as [SpeechRecognitionResult]s:
 * live [SpeechRecognitionResult.Partial] hypotheses as audio arrives and a
 * [SpeechRecognitionResult.Final] transcript for each completed utterance plus
 * one end-of-stream final. It performs no other work — no summarization, no
 * keyword extraction, no persistence.
 */
interface SpeechRecognitionEngine {

    /**
     * Transcribes [audio], returning a cold stream of recognition results.
     *
     * The returned flow is safe to collect from any dispatcher; all Vosk work
     * runs off the main thread. Each collection performs one recognition
     * session. Sessions are serialized so the underlying recognizer (reused
     * across sessions) is never touched concurrently.
     */
    fun recognize(audio: Flow<PCMChunk>): Flow<SpeechRecognitionResult>
}
