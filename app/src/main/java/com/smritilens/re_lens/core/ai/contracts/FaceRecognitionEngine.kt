package com.smritilens.re_lens.core.ai.contracts

import com.smritilens.re_lens.core.ai.models.RecognitionResult
import com.smritilens.re_lens.core.common.OperationResult

interface FaceRecognitionEngine {
    suspend fun generateEmbedding(snapshotPath: String): OperationResult<FloatArray>

    suspend fun recognize(snapshotPath: String): OperationResult<RecognitionResult>
}
