package com.smritilens.re_lens.core.vision

/**
 * Typed failure from comparing two embeddings.
 *
 * @property type The failure category (see [Type]).
 */
class EmbeddingComparisonException(
    val type: Type,
    message: String? = null
) : Exception(message) {

    enum class Type {
        /** The two vectors have different lengths. */
        MISMATCHED_VECTOR_SIZE,

        /** A vector contains no elements. */
        EMPTY_VECTOR,

        /** A vector contains a NaN or infinite value. */
        NON_FINITE_VALUES,

        /** A vector has zero magnitude, so cosine similarity is undefined. */
        ZERO_MAGNITUDE,

        /** The supplied threshold is not finite or lies outside `[-1, 1]`. */
        INVALID_THRESHOLD
    }
}
