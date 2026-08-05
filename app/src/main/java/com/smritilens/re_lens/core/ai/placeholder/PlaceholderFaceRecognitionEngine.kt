package com.smritilens.re_lens.core.ai.placeholder

import com.smritilens.re_lens.core.ai.contracts.FaceRecognitionEngine
import com.smritilens.re_lens.core.ai.models.RecognitionResult
import com.smritilens.re_lens.core.common.OperationResult

class PlaceholderFaceRecognitionEngine : FaceRecognitionEngine {
    override suspend fun generateEmbedding(snapshotPath: String): OperationResult<FloatArray> =
        throw UnsupportedOperationException("Not implemented yet.")

    override suspend fun recognize(snapshotPath: String): OperationResult<RecognitionResult> =
        throw UnsupportedOperationException("Not implemented yet.")
}
