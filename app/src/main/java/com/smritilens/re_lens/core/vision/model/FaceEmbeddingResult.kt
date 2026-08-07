package com.smritilens.re_lens.core.vision.model

/**
 * Immutable output of embedding one aligned face image.
 *
 * @property embedding The produced embedding and its metadata.
 * @property modelInputSize The side length (square) of the model input tensor
 *   the face was embedded at, in pixels.
 */
data class FaceEmbeddingResult(
    val embedding: FaceEmbedding,
    val modelInputSize: Int
)
