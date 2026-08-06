package com.smritilens.re_lens.core.ai.impl

import com.smritilens.re_lens.core.ai.contracts.FaceEmbeddingEngine
import com.smritilens.re_lens.core.ai.models.FaceEmbeddingResult
import com.smritilens.re_lens.core.common.OperationResult
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * TensorFlow Lite implementation of [FaceEmbeddingEngine], built on
 * [FaceEmbeddingGenerator]. Runs the blocking model inference off the main
 * thread and delegates all error handling to the generator's typed
 * [OperationResult] returns.
 */
@Singleton
class TFLiteFaceEmbeddingEngine @Inject constructor(
    private val generator: FaceEmbeddingGenerator,
    private val modelLoader: FaceModelLoader
) : FaceEmbeddingEngine {

    override suspend fun generateEmbedding(
        snapshotPath: String
    ): OperationResult<FaceEmbeddingResult> = withContext(Dispatchers.Default) {
        generator.generate(snapshotPath)
    }
}