package com.smritilens.re_lens.core.ai.impl

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Loads and owns an on-device Gemma LLM (`.gguf`) model for the MediaPipe
 * `LlmInference` task.
 *
 * The model is optional at build time: the real model file ([MODEL_ASSET_FILE])
 * is not bundled with the repo. This loader therefore returns [llmOrNull] when
 * the model is absent so callers can surface a typed error instead of crashing
 * or fabricating summaries. When the model IS present, a single [LlmInference]
 * instance is created lazily (once, thread-safe).
 *
 * Resolution order:
 * 1. A model file placed at `filesDir/{INTERNAL_MODEL_DIR}` (runtime download
 *    or copy target).
 * 2. A model file bundled under `assets/{MODEL_ASSET_DIR}` (copied out to
 *    internal storage automatically).
 */
@Singleton
class GemmaModelLoader @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    private var llm: LlmInference? = null

    /** True when an LLM model could be loaded. */
    fun isModelAvailable(): Boolean = llmOrNull() != null

    /**
     * Creates the [LlmInference] instance once and returns it, or `null` when
     * no model is present. Genuine load failures (a corrupt/invalid model file)
     * are rethrown so they are not mistaken for an absent model.
     */
    fun llmOrNull(): LlmInference? {
        llm?.let { return it }
        val file = resolveModelFile() ?: return null
        return try {
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(file.absolutePath)
                .setMaxTokens(MaxTokens)
                .setMaxTopK(TopK)
                .build()
            LlmInference.createFromOptions(context, options).also { llm = it }
        } catch (e: Exception) {
            throw ModelLoadError(e)
        }
    }

    /** Frees the native LLM resources. */
    fun close() {
        llm?.close()
        llm = null
    }

    private fun resolveModelFile(): File? {
        val internal = File(context.filesDir, INTERNAL_MODEL_FILE)
        if (internal.isFile) return internal
        return copyAssetModelOrNull()
    }

    private fun copyAssetModelOrNull(): File? {
        return try {
            context.assets.open(MODEL_ASSET_FILE).use { input ->
                val target = File(context.filesDir, MODEL_ASSET_FILE)
                target.outputStream().use { output -> input.copyTo(output) }
                target
            }
        } catch (e: IOException) {
            null
        }
    }

    companion object {
        /** File name inside `filesDir` where a runtime model may be placed. */
        const val INTERNAL_MODEL_FILE = "gemma_model.gguf"

        /** File name inside `assets` where a bundled model may be placed. */
        const val MODEL_ASSET_FILE = "gemma_model.gguf"

        /** Total number of tokens allowed for input + output. */
        const val MaxTokens = 1024

        /** Top-K sampling at each decoding step. */
        const val TopK = 64
    }
}
