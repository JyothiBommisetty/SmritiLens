package com.smritilens.re_lens.core.ai.impl

import android.content.Context
import com.smritilens.re_lens.core.provisioning.AtomicModelWrite
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import javax.inject.Inject
import javax.inject.Singleton
import org.tensorflow.lite.Interpreter

/**
 * Loads and owns a FaceNet `.tflite` model.
 *
 * The model is optional at build time: the real model file
 * ([MODEL_ASSET_FILE]) is not bundled with the repo. This loader therefore
 * returns [interpreterOrNull] when no model is present so callers can surface
 * a typed error instead of crashing or fabricating embeddings. When a model
 * IS present, a single [Interpreter] is created (in-process, thread-safe for
 * inference on consecutive inputs).
 *
 * Resolution order:
 * 1. A model file placed at `filesDir/{INTERNAL_MODEL_FILE}` (runtime download
 *    or copy target).
 * 2. A model file bundled under `assets/{MODEL_ASSET_FILE}` (copied out to
 *    internal storage automatically, atomically).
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

    /** True when the model exists and could be loaded. */
    fun isModelAvailable(): Boolean = interpreterOrNull() != null

    /**
     * Loads the interpreter once and returns it, or `null` when the model is
     * not present. Never throws for a missing model; genuine load errors (a
     * corrupt/malformed model) are rethrown so they are not mistaken for an
     * absent model.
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

    /** True when the interpreter has been created and cached. */
    fun isLoaded(): Boolean = interpreter != null

    /**
     * Reads the model from internal storage, copying the bundled asset out
     * there (atomically, streaming) when no internal model exists yet.
     */
    private fun readModelBufferOrNull(): MappedByteBuffer? {
        val internal = File(context.filesDir, INTERNAL_MODEL_FILE)
        if (!internal.isFile) {
            val copied = AtomicModelWrite.copyFile(
                target = internal,
                openSource = { context.assets.open(MODEL_ASSET_FILE) }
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

    /** Closes the interpreter, freeing the native resources. */
    fun close() {
        interpreter?.close()
        interpreter = null
    }

    companion object {
        const val MODEL_ASSET_FILE = "face_embedding.tflite"

        /** File name inside `filesDir` where a runtime model may be placed. */
        const val INTERNAL_MODEL_FILE = "face_embedding.tflite"

        /** Standard FaceNet input image size assumed by the preprocessor. */
        const val INPUT_SIZE = 160

        /** Standard FaceNet embedding output dimension. */
        const val OUTPUT_DIMENSION = 512
    }
}