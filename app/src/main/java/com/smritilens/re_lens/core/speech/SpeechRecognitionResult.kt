package com.smritilens.re_lens.core.speech

/**
 * A single event from the speech recognition engine's output stream.
 *
 * The engine emits zero or more [Partial] hypotheses, any number of [Final]
 * transcripts (one per recognized utterance, plus one end-of-stream final),
 * and at most one [Error] — after which the stream completes.
 */
sealed interface SpeechRecognitionResult {

    /** A live, non-finalized hypothesis. */
    data class Partial(val transcript: SpeechTranscript) : SpeechRecognitionResult

    /** A finalized utterance transcript or the end-of-stream transcript. */
    data class Final(val transcript: SpeechTranscript) : SpeechRecognitionResult

    /** A typed failure; emitted instead of throwing, then the stream ends. */
    data class Error(val error: SpeechRecognitionException) : SpeechRecognitionResult
}
