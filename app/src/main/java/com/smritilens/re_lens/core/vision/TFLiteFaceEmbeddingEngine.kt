package com.smritilens.re_lens.core.vision

import android.graphics.Bitmap
import com.smritilens.re_lens.core.vision.model.AlignedFaceImage
import com.smritilens.re_lens.core.vision.model.FaceEmbedding
import com.smritilens.re_lens.core.vision.model.FaceEmbeddingResult
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * TensorFlow Lite implementation of [FaceEmbeddingEngine] for the FaceNet
 * model managed by [FaceModelLoader].
 *
 * Performance: the direct [ByteBuffer]s and the pixel scratch array are
 * allocated once per engine instance and reused across calls; the model is
 * loaded once by the shared (singleton) [FaceModelLoader]; only the produced
 * `FloatArray` is allocated per call. Inference runs on `Dispatchers.Default`,
 * off the main thread, and is measured per call.
 *
 * Threading: the interpreter is shared through the singleton [FaceModelLoader]
 * and `run()` is serialized on it, so concurrent [embed] calls from different
 * engine instances are safe (each instance owns its own buffers).
 */
class TFLiteFaceEmbeddingEngine @Inject constructor(
    private val modelLoader: FaceModelLoader
) : FaceEmbeddingEngine {

    private var inputBuffer: ByteBuffer? = null
    private var outputBuffer: ByteBuffer? = null
    private var pixels: IntArray? = null

    override suspend fun embed(alignedFace: AlignedFaceImage): FaceEmbeddingResult =
        withContext(Dispatchers.Default) {
            val bitmap = validateBitmap(alignedFace)
            val interpreter = modelLoader.requireInterpreter()
            val input = inputBuffer()
            val output = outputBuffer()
            fillInput(bitmap, input)

            val startedAt = System.nanoTime()
            try {
                input.rewind()
                synchronized(interpreter) {
                    interpreter.run(input, output)
                }
            } catch (e: Exception) {
                throw FaceEmbeddingException(
                    FaceEmbeddingException.Type.INFERENCE_FAILURE,
                    "FaceNet inference failed.",
                    e
                )
            }
            val inferenceTimeMillis = (System.nanoTime() - startedAt) / NANOS_PER_MILLI

            val vector = readOutput(output)
            if (vector.size != FaceModelLoader.OUTPUT_DIMENSION) {
                throw FaceEmbeddingException(
                    FaceEmbeddingException.Type.INVALID_OUTPUT_LENGTH,
                    "Unexpected output vector length ${vector.size}; " +
                        "expected ${FaceModelLoader.OUTPUT_DIMENSION}."
                )
            }

            FaceEmbeddingResult(
                embedding = FaceEmbedding(
                    embedding = vector,
                    vectorSize = vector.size,
                    inferenceTimeMillis = inferenceTimeMillis,
                    modelVersion = FaceModelLoader.MODEL_VERSION
                ),
                modelInputSize = FaceModelLoader.INPUT_SIZE
            )
        }

    /** Ensures the aligned face is a live, model-sized ARGB bitmap. */
    private fun validateBitmap(alignedFace: AlignedFaceImage): Bitmap {
        val bitmap = alignedFace.bitmap
        if (bitmap.isRecycled) {
            throw FaceEmbeddingException(
                FaceEmbeddingException.Type.INVALID_INPUT,
                "The aligned face bitmap has been recycled."
            )
        }
        if (bitmap.width != FaceModelLoader.INPUT_SIZE ||
            bitmap.height != FaceModelLoader.INPUT_SIZE
        ) {
            throw FaceEmbeddingException(
                FaceEmbeddingException.Type.INVALID_INPUT,
                "The aligned face must be ${FaceModelLoader.INPUT_SIZE}x" +
                    "${FaceModelLoader.INPUT_SIZE}, got ${bitmap.width}x${bitmap.height}."
            )
        }
        if (bitmap.config != Bitmap.Config.ARGB_8888) {
            throw FaceEmbeddingException(
                FaceEmbeddingException.Type.INVALID_INPUT,
                "The aligned face must be ARGB_8888, got ${bitmap.config}."
            )
        }
        return bitmap
    }

    private fun inputBuffer(): ByteBuffer {
        inputBuffer?.let { return it.apply { rewind() } }
        return ByteBuffer.allocateDirect(
            FaceModelLoader.INPUT_SIZE * FaceModelLoader.INPUT_SIZE *
                FaceModelLoader.INPUT_CHANNELS * BYTES_PER_FLOAT
        ).order(ByteOrder.nativeOrder()).also { inputBuffer = it }
    }

    private fun outputBuffer(): ByteBuffer {
        outputBuffer?.let { return it.apply { rewind() } }
        return ByteBuffer.allocateDirect(
            FaceModelLoader.OUTPUT_DIMENSION * BYTES_PER_FLOAT
        ).order(ByteOrder.nativeOrder()).also { outputBuffer = it }
    }

    private fun pixels(): IntArray {
        pixels?.let { return it }
        return IntArray(FaceModelLoader.INPUT_SIZE * FaceModelLoader.INPUT_SIZE)
            .also { pixels = it }
    }

    /** Copies [bitmap] into [input] as a `[1,160,160,3]` tensor normalized to `[-1, 1]`. */
    private fun fillInput(bitmap: Bitmap, input: ByteBuffer) {
        val size = FaceModelLoader.INPUT_SIZE
        val scratch = pixels()
        bitmap.getPixels(scratch, 0, size, 0, 0, size, size)
        for (pixel in scratch) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            input.putFloat((r / 127.5f) - 1f)
            input.putFloat((g / 127.5f) - 1f)
            input.putFloat((b / 127.5f) - 1f)
        }
    }

    private fun readOutput(output: ByteBuffer): FloatArray {
        output.rewind()
        val floatBuffer = output.asFloatBuffer()
        val vector = FloatArray(floatBuffer.remaining())
        floatBuffer.get(vector)
        return vector
    }

    private companion object {
        const val BYTES_PER_FLOAT = 4
        const val NANOS_PER_MILLI = 1_000_000L
    }
}
