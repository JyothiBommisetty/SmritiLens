package com.smritilens.re_lens.core.vision

/**
 * Typed failure from the face-embedding pipeline.
 *
 * @property type The failure category (see [Type]).
 */
class FaceEmbeddingException(
    val type: Type,
    message: String? = null,
    cause: Throwable? = null
) : Exception(message, cause) {

    enum class Type {
        /** The FaceNet model asset is not bundled / could not be located. */
        MODEL_NOT_AVAILABLE,

        /** The model asset exists but is corrupt or malformed. */
        MODEL_LOAD_FAILURE,

        /** The aligned face is not a valid model input bitmap. */
        INVALID_INPUT,

        /** The model's input/output tensor shapes violate the FaceNet contract. */
        INVALID_TENSOR_SHAPE,

        /** The produced output vector has an unexpected length. */
        INVALID_OUTPUT_LENGTH,

        /** TFLite inference failed at runtime. */
        INFERENCE_FAILURE
    }
}
