package com.smritilens.re_lens.core.vision

import com.smritilens.re_lens.core.vision.model.AlignedFaceImage
import com.smritilens.re_lens.core.vision.model.FaceEmbeddingResult

/**
 * Produces fixed-size face embeddings from aligned face images.
 *
 * This is the embedding boundary: it knows nothing about repositories, Room,
 * recognition, cosine similarity, people, or UI. It only turns an
 * [AlignedFaceImage] into an immutable [FaceEmbeddingResult]. Embeddings are
 * never compared or classified here — matching is a later capability.
 *
 * Contract:
 * - Accepts only [AlignedFaceImage] (the 160x160 upright output of the Face
 *   Cropper).
 * - Must run inference off the main thread (the implementation uses
 *   `Dispatchers.Default`) and must never block it.
 * - Must not fabricate embeddings: a result is produced only by real model
 *   inference, and the model being absent is a typed [FaceEmbeddingException].
 * - The model is loaded once by the shared [FaceModelLoader] and never reloaded
 *   per call; tensor buffers are reused across calls.
 */
interface FaceEmbeddingEngine {

    /**
     * Embeds [alignedFace] and returns the produced vector.
     *
     * @throws FaceEmbeddingException with a typed [FaceEmbeddingException.Type]
     *   when the input is invalid, the model is unavailable or malformed, or
     *   inference fails.
     */
    suspend fun embed(alignedFace: AlignedFaceImage): FaceEmbeddingResult
}
