package com.smritilens.re_lens.core.speech

import android.content.Context
import com.smritilens.re_lens.core.audio.AudioConfiguration
import com.smritilens.re_lens.core.provisioning.AtomicModelWrite
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import org.vosk.Model

/**
 * Loads and owns the Vosk speech model.
 *
 * The model is optional at build time: the language model (a directory such as
 * `vosk-model-small-en-us`) is not bundled with the repo. This loader returns
 * `null` from [modelOrNull] when no model is present so callers can surface a
 * typed [SpeechRecognitionException.Type.MODEL_NOT_AVAILABLE] error instead of
 * crashing or fabricating transcripts.
 *
 * Resolution order:
 * 1. A model directory placed at `filesDir/{INTERNAL_MODEL_DIR}` (runtime
 *    download or copy target).
 * 2. A model directory bundled under `assets/{MODEL_ASSET_DIR}` (the standard
 *    Vosk Android pattern; copied out to internal storage automatically,
 *    recursively — Vosk models are directory trees).
 *
 * The model is loaded once (lazy) and cached for the process lifetime.
 */
@Singleton
class SpeechModelLoader @Inject constructor(
    @param:ApplicationContext private val context: Context
) : SpeechModelSource {

    private var model: Model? = null

    override val sampleRate: Float = AudioConfiguration.SAMPLE_RATE_HZ.toFloat()

    /** True when a speech model could be loaded. */
    fun isModelAvailable(): Boolean = modelOrNull() != null

    override fun modelOrNull(): Model? {
        model?.let { return it }
        val directory = resolveModelDirectory() ?: return null
        return try {
            Model(directory.absolutePath).also { model = it }
        } catch (e: Exception) {
            throw SpeechRecognitionException(
                SpeechRecognitionException.Type.MODEL_LOAD_FAILURE,
                "The Vosk model at ${directory.path} is corrupt or malformed.",
                e
            )
        }
    }

    /** True when the native model has been created and cached. */
    fun isLoaded(): Boolean = model != null

    override fun requireModel(): Model = modelOrNull()
        ?: throw SpeechRecognitionException(
            SpeechRecognitionException.Type.MODEL_NOT_AVAILABLE,
            "Vosk model is not available. Add ${MODEL_ASSET_DIR} to assets " +
                "or place a model at ${INTERNAL_MODEL_DIR}."
        )

    /** Frees the native model resources. */
    fun close() {
        model?.close()
        model = null
    }

    private fun resolveModelDirectory(): File? {
        val internal = File(context.filesDir, INTERNAL_MODEL_DIR)
        if (internal.isDirectory) return internal
        return copyAssetModelOrNull()
    }

    /**
     * Copies the bundled asset tree out to internal storage atomically: the
     * tree is written to a `.tmp` sibling and published by rename, so a crash
     * mid-copy never leaves a partial directory that would look installed.
     * The target is never overwritten once a model exists there.
     */
    private fun copyAssetModelOrNull(): File? {
        val target = File(context.filesDir, INTERNAL_MODEL_DIR)
        val copied = AtomicModelWrite.copyTree(
            target = target,
            listChildren = { relative ->
                val assetPath =
                    if (relative.isEmpty()) MODEL_ASSET_DIR else "$MODEL_ASSET_DIR/$relative"
                context.assets.list(assetPath)?.toList()
            },
            openSource = { relative -> context.assets.open("$MODEL_ASSET_DIR/$relative") }
        )
        return if (copied) target else null
    }

    companion object {
        /** Directory inside `filesDir` where a runtime model may be placed. */
        const val INTERNAL_MODEL_DIR = "vosk-model"

        /** Directory inside `assets` where a bundled model may be placed. */
        const val MODEL_ASSET_DIR = "vosk-model-en-us"
    }
}
