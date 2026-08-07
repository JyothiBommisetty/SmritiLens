package com.smritilens.re_lens.core.vision

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import javax.inject.Inject
import javax.inject.Singleton
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.Tensor

/**
 * Loads and owns the FaceNet `.tflite` model bundled in `assets`.
 *
 * The model is optional at build time: the real model file
 * ([MODEL_ASSET_FILE]) is not bundled with the repo. This loader therefore
 * returns `null` from [interpreterOrNull] when the asset is absent so callers
 * can surface a typed [FaceEmbeddingException.Type.MODEL_NOT_AVAILABLE] error
 * ([requireInterpreter] does that directly) instead of crashing or fabricating
 * embeddings. When the asset IS present, a single [Interpreter] is created
 * once (lazy), cached for the process lifetime, and its tensor contract is
 * validated up front.
 *
 * The expected input/output layout follows the standard MobileNet-style
 * FaceNet contract: a `[1, INPUT_SIZE, INPUT_SIZE, INPUT_CHANNELS]` `FLOAT32`
 * input and a `OUTPUT_DIMENSION`-element `float` output (the D-length
 * embedding).
 *
 * Threading: a single [Interpreter] is safe for sequential calls from multiple
 * threads; concurrent `run()` calls are serialized by the embedding engine.
 */
@Singleton
class FaceModelLoader @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    private var interpreter: Interpreter? = null

    /** True when the model asset exists and could be loaded. */
    fun isModelAvailable(): Boolean = interpreterOrNull() != null

    /**
     * Loads the interpreter once and returns it, or `null` when the model is
     * not present in `assets`. Never throws for a missing asset; a genuine
     * load error (a corrupt/malformed model) is rethrown as a typed
     * [FaceEmbeddingException] so it is not mistaken for an absent model.
     * Validates the input/output tensor contract before returning.
     */
    fun interpreterOrNull(): Interpreter? {
        interpreter?.let { return it }
        val buffer = readModelBufferOrNull() ?: return null
        val loaded = try {
            Interpreter(buffer)
        } catch (e: Exception) {
            throw FaceEmbeddingException(
                FaceEmbeddingException.Type.MODEL_LOAD_FAILURE,
                "The model asset ${MODEL_ASSET_FILE} is corrupt or malformed.",
                e
            )
        }
        validateTensorContract(loaded)
        interpreter = loaded
        return loaded
    }

    /**
     * Returns the interpreter or throws
     * [FaceEmbeddingException.Type.MODEL_NOT_AVAILABLE] when the model is not
     * bundled. Use this when an embedding is mandatory.
     */
    fun requireInterpreter(): Interpreter = interpreterOrNull()
        ?: throw FaceEmbeddingException(
            FaceEmbeddingException.Type.MODEL_NOT_AVAILABLE,
            "FaceNet model is not available. Add ${MODEL_ASSET_FILE} to assets."
        )

    /** Name of the model file, used for diagnostics and display. */
    val modelFileName: String = MODEL_ASSET_FILE

    /** Closes the interpreter, freeing the native resources. */
    fun close() {
        interpreter?.close()
        interpreter = null
    }

    private fun readModelBufferOrNull(): MappedByteBuffer? {
        return try {
            context.resources.assets.openFd(MODEL_ASSET_FILE).use { afd ->
                FileInputStream(afd.fileDescriptor).use { input ->
                    input.channel.map(
                        FileChannel.MapMode.READ_ONLY,
                        afd.startOffset,
                        afd.declaredLength
                    )
                }
            }
        } catch (e: FileNotFoundException) {
            null
        }
    }

    /** Rejects models whose tensors do not match the FaceNet contract. */
    private fun validateTensorContract(interpreter: Interpreter) {
        val input = interpreter.getInputTensor(0)
        if (input.dataType() != DataType.FLOAT32) {
            throw FaceEmbeddingException(
                FaceEmbeddingException.Type.INVALID_TENSOR_SHAPE,
                "Expected a FLOAT32 input tensor, got ${input.dataType()}."
            )
        }
        val inputShape = input.shape()
        if (inputShape.size != 4 ||
            inputShape[0] != 1 ||
            inputShape[1] != INPUT_SIZE ||
            inputShape[2] != INPUT_SIZE ||
            inputShape[3] != INPUT_CHANNELS
        ) {
            throw FaceEmbeddingException(
                FaceEmbeddingException.Type.INVALID_TENSOR_SHAPE,
                "Unexpected input tensor shape ${inputShape.contentToString()}; " +
                    "expected [1, $INPUT_SIZE, $INPUT_SIZE, $INPUT_CHANNELS]."
            )
        }
        val outputShape = interpreter.getOutputTensor(0).shape()
        val outputLength = outputShape.fold(1) { product, dim -> product * dim }
        if (outputLength != OUTPUT_DIMENSION) {
            throw FaceEmbeddingException(
                FaceEmbeddingException.Type.INVALID_TENSOR_SHAPE,
                "Unexpected output tensor shape ${outputShape.contentToString()}; " +
                    "expected an output of $OUTPUT_DIMENSION floats."
            )
        }
    }

    companion object {
        const val MODEL_ASSET_FILE = "face_embedding.tflite"

        /** Standard FaceNet input image size (side length, square). */
        const val INPUT_SIZE = 160

        /** Channels of the RGB input tensor. */
        const val INPUT_CHANNELS = 3

        /** Standard FaceNet embedding output dimension. */
        const val OUTPUT_DIMENSION = 512

        /**
         * Version of the FaceNet model contract this pipeline is built
         * against; recorded on every produced [model.FaceEmbedding].
         */
        const val MODEL_VERSION = "1.0"
    }
}
