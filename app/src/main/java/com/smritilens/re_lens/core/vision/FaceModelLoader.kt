package com.smritilens.re_lens.core.vision

import android.content.Context
import com.smritilens.re_lens.core.provisioning.AtomicModelWrite
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import javax.inject.Inject
import javax.inject.Singleton
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.Tensor

/**
 * Loads and owns the FaceNet `.tflite` model.
 *
 * The model is optional at build time: the real model file
 * ([MODEL_ASSET_FILE]) is not bundled with the repo. This loader therefore
 * returns `null` from [interpreterOrNull] when no model is present so callers
 * can surface a typed [FaceEmbeddingException.Type.MODEL_NOT_AVAILABLE] error
 * ([requireInterpreter] does that directly) instead of crashing or fabricating
 * embeddings. When a model IS present, a single [Interpreter] is created
 * once (lazy), cached for the process lifetime, and its tensor contract is
 * validated up front.
 *
 * Resolution order (matching the other model loaders):
 * 1. A model file placed at `filesDir/{INTERNAL_MODEL_FILE}` (runtime download
 *    or copy target).
 * 2. A model file bundled under `assets/{MODEL_ASSET_FILE}` (copied out to
 *    internal storage automatically, atomically).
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

    /** True when a model exists and could be loaded. */
    fun isModelAvailable(): Boolean = interpreterOrNull() != null

    /**
     * Loads the interpreter once and returns it, or `null` when the model is
     * not present anywhere. Never throws for a missing model; a genuine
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
                "The model ${MODEL_ASSET_FILE} is corrupt or malformed.",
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
     * present anywhere. Use this when an embedding is mandatory.
     */
    fun requireInterpreter(): Interpreter = interpreterOrNull()
        ?: throw FaceEmbeddingException(
            FaceEmbeddingException.Type.MODEL_NOT_AVAILABLE,
            "FaceNet model is not available. Add ${MODEL_ASSET_FILE} to assets " +
                "or place a model at filesDir/${INTERNAL_MODEL_FILE}."
        )

    /** Name of the model file, used for diagnostics and display. */
    val modelFileName: String = MODEL_ASSET_FILE

    /** Closes the interpreter, freeing the native resources. */
    fun close() {
        interpreter?.close()
        interpreter = null
    }

    private fun readModelBufferOrNull(): MappedByteBuffer? =
        readModelBufferOrNull(context.filesDir) { context.assets.open(MODEL_ASSET_FILE) }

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

        /** File name inside `filesDir` where a runtime model may be placed. */
        const val INTERNAL_MODEL_FILE = "face_embedding.tflite"

        /**
         * Resolves the model buffer from [filesDir] and [openAsset].
         *
         * Pure `java.io` (no Android APIs), so the resolution order and the
         * atomic asset copy are exercised in JVM unit tests. Resolution order:
         * 1. A model file at `filesDir/{INTERNAL_MODEL_FILE}` — mapped directly.
         * 2. Otherwise the asset opened by [openAsset] is copied out atomically
         *    ([AtomicModelWrite]: `.tmp` + rename) and mapped.
         * Returns `null` when no model exists or the produced file is empty. A
         * known-good internal file is never overwritten.
         */
        internal fun readModelBufferOrNull(
            filesDir: File,
            openAsset: () -> InputStream
        ): MappedByteBuffer? {
            val internal = File(filesDir, INTERNAL_MODEL_FILE)
            if (!internal.isFile) {
                val copied = AtomicModelWrite.copyFile(
                    target = internal,
                    openSource = openAsset
                )
                if (!copied) return null
            }
            if (internal.length() == 0L) return null
            return try {
                FileInputStream(internal).use { input ->
                    input.channel.map(FileChannel.MapMode.READ_ONLY, 0L, internal.length())
                }
            } catch (e: IOException) {
                null
            }
        }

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
