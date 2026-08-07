package com.smritilens.re_lens.core.vision

/**
 * Typed failure from the recognition pipeline.
 *
 * @property type The failure category (see [Type]).
 */
class RecognitionException(
    val type: Type,
    message: String? = null,
    cause: Throwable? = null
) : Exception(message, cause) {

    enum class Type {
        /** Generating the query embedding failed (see [FaceEmbeddingException]). */
        EMBEDDING_FAILED,

        /** The produced query embedding is empty, non-finite, or zero-magnitude. */
        UNUSABLE_QUERY,

        /** Loading registered embeddings from the repository failed. */
        GALLERY_LOAD_FAILED,

        /** Loading people (for names) from the repository failed. */
        PEOPLE_LOAD_FAILED
    }
}
