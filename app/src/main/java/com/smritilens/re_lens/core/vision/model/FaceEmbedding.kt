package com.smritilens.re_lens.core.vision.model

/**
 * Immutable feature vector produced by embedding a single aligned face.
 *
 * @property embedding The fixed-size embedding (one `Float` per dimension).
 *   Produced only by real model inference — never fabricated.
 * @property vectorSize Length of [embedding].
 * @property inferenceTimeMillis Wall-clock time the TFLite inference itself
 *   took, in milliseconds.
 * @property modelVersion Version string of the model contract that produced
 *   this embedding (see `FaceModelLoader.MODEL_VERSION`).
 */
data class FaceEmbedding(
    val embedding: FloatArray,
    val vectorSize: Int,
    val inferenceTimeMillis: Long,
    val modelVersion: String
)
