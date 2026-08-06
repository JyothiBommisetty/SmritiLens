package com.smritilens.re_lens.core.ai.impl

import com.smritilens.re_lens.core.ai.exceptions.ModelNotAvailableError
import com.smritilens.re_lens.core.ai.models.FaceEmbeddingResult
import com.smritilens.re_lens.core.common.OperationResult
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Runs the FaceNet model over an image snapshot and produces a
 * [FaceEmbeddingResult].
 *
 * All failure paths are returned as [OperationResult.Error] — the model being
 * absent maps to a typed [ModelNotAvailableError], an undecodable snapshot or
 * an inference failure map to generic errors. No fake embeddings are ever
 * produced: [OperationResult.Success] is only returned after a real model
 * inference completes.
 */
@Singleton
class FaceEmbeddingGenerator @Inject constructor(
    private val modelLoader: FaceModelLoader,
    private val preprocessor: FacePreprocessor
) {

    fun generate(snapshotPath: String): OperationResult<FaceEmbeddingResult> {
        if (!modelLoader.isModelAvailable()) {
            return OperationResult.Error(
                message = "FaceNet model is not available. " +
                    "Add ${FaceModelLoader.MODEL_ASSET_FILE} to assets.",
                cause = ModelNotAvailableError(
                    "Missing model asset ${FaceModelLoader.MODEL_ASSET_FILE}."
                )
            )
        }
        return try {
            val interpreter = modelLoader.interpreterOrNull()
                ?: return OperationResult.Error(
                    message = "FaceNet model is not available.",
                    cause = ModelNotAvailableError(
                        "Model asset ${FaceModelLoader.MODEL_ASSET_FILE} could not be loaded."
                    )
                )
            val input = preprocessor.preprocess(snapshotPath)
                ?: return OperationResult.Error(
                    message = "Could not decode the snapshot as an image.",
                    cause = IOException("Unreadable snapshot: $snapshotPath")
                )
            val output = FloatArray(FaceModelLoader.OUTPUT_DIMENSION)
            interpreter.run(input, output)
            OperationResult.Success(
                FaceEmbeddingResult(
                    snapshotPath = snapshotPath,
                    embedding = output,
                    modelName = modelLoader.modelFileName,
                    embeddingDimension = FaceModelLoader.OUTPUT_DIMENSION,
                    generatedAt = Instant.now()
                )
            )
        } catch (e: Exception) {
            OperationResult.Error(
                message = "Face embedding generation failed.",
                cause = e
            )
        }
    }
}