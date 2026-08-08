package com.smritilens.re_lens.core.memory

/**
 * Typed failure from the summarization pipeline.
 *
 * @property type the failure category (see [Type]).
 */
class SummarizationException(
    val type: Type,
    message: String? = null,
    cause: Throwable? = null
) : Exception(message, cause) {

    enum class Type {
        /** No Gemma model is present on the device. */
        MODEL_NOT_AVAILABLE,

        /** The model file exists but could not be loaded. */
        MODEL_LOAD_FAILURE,

        /** The artifact has no transcript to summarize. */
        INVALID_INPUT,

        /** The model failed while generating the response. */
        INFERENCE_FAILURE,

        /** The model output could not be parsed into a summary. */
        PARSE_FAILURE
    }
}
