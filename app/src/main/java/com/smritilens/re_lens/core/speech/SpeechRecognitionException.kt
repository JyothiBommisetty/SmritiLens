package com.smritilens.re_lens.core.speech

/**
 * Typed failure from the speech recognition pipeline.
 *
 * @property type The failure category (see [Type]).
 */
class SpeechRecognitionException(
    val type: Type,
    message: String? = null,
    cause: Throwable? = null
) : Exception(message, cause) {

    enum class Type {
        /** No Vosk model is bundled or present on device. */
        MODEL_NOT_AVAILABLE,

        /** The model/recognizer exists but failed to initialize. */
        MODEL_LOAD_FAILURE,

        /** Feeding audio into the recognizer failed at runtime. */
        INFERENCE_FAILURE
    }
}
