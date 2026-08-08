package com.smritilens.re_lens.core.memory

import com.google.mediapipe.tasks.genai.llminference.LlmInference

/**
 * Provides the on-device Gemma model to the summarization engine.
 *
 * Model loading is kept behind this small interface so the engine can be
 * exercised in pure-JVM tests (where the MediaPipe native library is
 * unavailable) by faking the source.
 */
interface SummaryModelSource {

    /**
     * Identifier of the model this source loads, stamped onto every
     * [ConversationSummary] it produces.
     */
    val modelVersion: String

    /**
     * Returns the lazily-loaded [LlmInference], or `null` when no model is
     * present on the device. A genuine load failure (a corrupt model file) is
     * rethrown as a [SummarizationException.Type.MODEL_LOAD_FAILURE], never
     * mistaken for an absent model.
     */
    fun llmOrNull(): LlmInference?

    /**
     * Returns the [LlmInference] or throws
     * [SummarizationException.Type.MODEL_NOT_AVAILABLE] when none is present.
     */
    fun requireLlm(): LlmInference
}
