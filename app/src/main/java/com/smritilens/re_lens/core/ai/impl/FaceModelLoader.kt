package com.smritilens.re_lens.core.ai.impl

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.FileNotFoundException
import java.nio.ByteBuffer
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import javax.inject.Inject
import javax.inject.Singleton
import org.tensorflow.lite.Interpreter

/**
 * Loads and owns a FaceNet `.tflite` model bundled in `assets`.
 *
 * The model is optional at build time: the real model file
 * ([MODEL_ASSET_FILE]) is not bundled with the repo. This loader therefore
 * returns [interpreterOrNull] when the asset is absent so callers can surface
 * a typed error instead of crashing or fabricating embeddings. When the asset
 * IS present, a single [Interpreter] is created (in-process, thread-safe for
 * inference on consecutive inputs).
 *
 * The expected input/output layout follows the standard MobileNet-style
 * FaceNet contract: `[1, H, W, 3]` `float` input and a `[1, D]` `float`
 * output (the D-length embedding).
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
     * not present in `assets`. Never throws for a missing asset; genuine load
     * errors (a corrupt/malformed model) are rethrown so they are not
     * mistaken for an absent model.
     */
    fun interpreterOrNull(): Interpreter? {
        interpreter?.let { return it }
        val buffer = readModelBufferOrNull() ?: return null
        return try {
            Interpreter(buffer).also { interpreter = it }
        } catch (e: Exception) {
            throw ModelLoadError(e)
        }
    }

    /** Name of the model file, used for diagnostics and display. */
    val modelFileName: String = MODEL_ASSET_FILE

    private fun readModelBufferOrNull(): MappedByteBuffer? {
        return try {
            context.resources.assets.openFd(MODEL_ASSET_FILE).use { afd ->
                java.io.FileInputStream(afd.fileDescriptor).use { input ->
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

    /** Closes the interpreter, freeing the native resources. */
    fun close() {
        interpreter?.close()
        interpreter = null
    }

    companion object {
        const val MODEL_ASSET_FILE = "face_embedding.tflite"

        /** Standard FaceNet input image size assumed by the preprocessor. */
        const val INPUT_SIZE = 160

        /** Standard FaceNet embedding output dimension. */
        const val OUTPUT_DIMENSION = 512
    }
}

/** Wraps a genuine TensorFlow Lite model-loading failure (corrupt asset). */
internal class ModelLoadError(cause: Throwable) : Exception(
    "Failed to load the FaceNet model from assets: ${cause.message}",
    cause
)