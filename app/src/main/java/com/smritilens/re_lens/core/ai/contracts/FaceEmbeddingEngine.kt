package com.smritilens.re_lens.core.ai.contracts

import com.smritilens.re_lens.core.ai.models.FaceEmbeddingResult
import com.smritilens.re_lens.core.common.OperationResult

/**
 * Produces fixed-size face embeddings from image snapshots using an on-device
 * FaceNet model. Embedding generation is the foundation of enrolment and
 * recognition (matching is a separate, later capability).
 *
 * Implementations must return [OperationResult.Error] with a
 * [com.smritilens.re_lens.core.ai.exceptions.ModelNotAvailableError] cause when
 * the model is missing from `assets` — never throw and never fabricate
 * embeddings.
 */
interface FaceEmbeddingEngine {
    suspend fun generateEmbedding(snapshotPath: String): OperationResult<FaceEmbeddingResult>
}