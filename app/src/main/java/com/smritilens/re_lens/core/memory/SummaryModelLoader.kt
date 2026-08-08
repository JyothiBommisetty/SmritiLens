package com.smritilens.re_lens.core.memory

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Loads and owns the on-device Gemma LLM (`.gguf`) model for the MediaPipe
 * `LlmInference` task.
 *
 * The model is optional at build time: the real model file ([MODEL_ASSET_FILE])
 * is not bundled with the repo. This loader therefore returns `null` from
 * [llmOrNull] when the model is absent so callers can surface a typed
 * [SummarizationException.Type.MODEL_NOT_AVAILABLE] error instead of crashing
 * or fabricating summaries. When the model IS present, a single [LlmInference]
 * instance is created lazily and reused for the process lifetime (creation is
 * synchronized, so the model loads exactly once).
 *
 * Resolution order:
 * 1. A model file placed at `filesDir/{INTERNAL_MODEL_FILE}` (runtime download
 *    or copy target).
 * 2. A model file bundled under `assets/{MODEL_ASSET_FILE}` (copied out to
 *    internal storage automatically).
 */
@Singleton
class SummaryModelLoader @Inject constructor(
    @param:ApplicationContext private val context: Context
) : SummaryModelSource {

    private var llm: LlmInference? = null

    override val modelVersion: String = MODEL_VERSION

    /** True when a Gemma model could be loaded. */
    fun isModelAvailable(): Boolean = llmOrNull() != null

    /**
     * Creates the [LlmInference] instance once and returns it, or `null` when
     * no model is present. Genuine load failures (a corrupt/invalid model file)
     * are rethrown as a typed [SummarizationException.Type.MODEL_LOAD_FAILURE]
     * so they are not mistaken for an absent model.
     */
    @Synchronized
    override fun llmOrNull(): LlmInference? {
        llm?.let { return it }
        val file = resolveModelFile() ?: return null
        return try {
            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(file.absolutePath)
                .setMaxTokens(MAX_TOKENS)
                .setMaxTopK(TOP_K)
                .build()
            LlmInference.createFromOptions(context, options).also { llm = it }
        } catch (e: Exception) {
            throw SummarizationException(
                SummarizationException.Type.MODEL_LOAD_FAILURE,
                "The Gemma model at ${file.path} is corrupt or malformed.",
                e
            )
        }
    }

    override fun requireLlm(): LlmInference = llmOrNull()
        ?: throw SummarizationException(
            SummarizationException.Type.MODEL_NOT_AVAILABLE,
            "Gemma model is not available. Add ${MODEL_ASSET_FILE} to assets " +
                "or place a model at ${INTERNAL_MODEL_FILE}."
        )

    /** Frees the native LLM resources. */
    @Synchronized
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
        const val MAX_TOKENS = 1024

        /** Top-K sampling at each decoding step. */
        const val TOP_K = 64

        /** Identifier of the expected model family, stamped on summaries. */
        const val MODEL_VERSION = "gemma-gguf"
    }
}
