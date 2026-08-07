package com.smritilens.re_lens.core.speech

/**
 * One transcript emitted by the speech recognition pipeline.
 *
 * @property text the recognized text (may be empty for silence)
 * @property isPartial `true` for a live hypothesis, `false` for a finalized
 *   segment or the end-of-stream transcript
 * @property confidence average per-word confidence when the model provided it
 *   (always `null` for partials; Vosk exposes word confidences only on final
 *   results)
 * @property timestamp wall-clock time the transcript was produced, UTC ms
 */
data class SpeechTranscript(
    val text: String,
    val isPartial: Boolean,
    val confidence: Float?,
    val timestamp: Long
)
