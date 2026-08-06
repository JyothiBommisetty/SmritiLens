package com.smritilens.re_lens.core.ai.models

import java.time.Instant

/**
 * Result of generating a face embedding from an image snapshot.
 *
 * @param snapshotPath the image source that was embedded.
 * @param embedding the fixed-size feature vector (FaceNet output), one Float
 *   per dimension. Never fabricated — produced only by real model inference.
 * @param modelName name of the model loaded from `assets`.
 * @param embeddingDimension length of [embedding].
 * @param generatedAt when the embedding was computed.
 */
data class FaceEmbeddingResult(
    val snapshotPath: String,
    val embedding: FloatArray,
    val modelName: String,
    val embeddingDimension: Int,
    val generatedAt: Instant
)