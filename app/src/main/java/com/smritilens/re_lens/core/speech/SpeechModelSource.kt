package com.smritilens.re_lens.core.speech

import org.vosk.Model

/**
 * Provides the Vosk speech model to the recognition engine.
 *
 * Model loading is intentionally kept behind this small interface so the
 * engine can be exercised in pure-JVM tests (where the native Vosk library is
 * unavailable) by faking the model source.
 */
interface SpeechModelSource {

    /**
     * Returns the lazily-loaded model, or `null` when no model is present on
     * the device. A genuine load failure (a corrupt model directory) is
     * rethrown as a [SpeechRecognitionException], never mistaken for an absent
     * model.
     */
    fun modelOrNull(): Model?

    /**
     * Returns the model or throws
     * [SpeechRecognitionException.Type.MODEL_NOT_AVAILABLE] when none is
     * present. Use when recognition is mandatory.
     */
    fun requireModel(): Model

    /** Sample rate the model expects (Vosk standard: 16 kHz). */
    val sampleRate: Float
}
