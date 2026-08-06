package com.smritilens.re_lens.core.ai.impl

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import org.vosk.Model

/**
 * Loads and owns a Vosk speech model.
 *
 * The model is optional at build time: the language model (a model directory
 * such as `vosk-model-small-en-us`) is not bundled with the repo. This loader
 * therefore returns [modelOrNull] when no model is present so callers can
 * surface a typed error instead of crashing or fabricating transcripts.
 *
 * Resolution order:
 * 1. A model directory placed at `filesDir/vosk-model` (runtime download or
 *    copy target).
 * 2. A model directory bundled under `assets/{MODEL_ASSET_DIR}` (the standard
 *    Vosk Android pattern; copied out to internal storage automatically).
 *
 * When neither exists, `null` is returned.
 */
@Singleton
class SpeechModelLoader @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    private var model: Model? = null

    /** True when a speech model could be loaded. */
    fun isModelAvailable(): Boolean = modelOrNull() != null

    /**
     * Loads the model once and returns it, or `null` when no model is present.
     * Genuine load failures (a corrupt/invalid model directory) are rethrown
     * so they are not mistaken for an absent model.
     */
    fun modelOrNull(): Model? {
        model?.let { return it }
        val directory = resolveModelDirectory() ?: return null
        return try {
            Model(directory.absolutePath).also { model = it }
        } catch (e: Exception) {
            throw ModelLoadError(e)
        }
    }

    /** Sample rate the loaded model expects; Vosk standard is 16 kHz mono. */
    val sampleRate: Float = 16000f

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

    private fun copyAssetModelOrNull(): File? {
        return try {
            val assetNames = context.assets.list(MODEL_ASSET_DIR)
            if (assetNames.isNullOrEmpty()) return null
            val target = File(context.filesDir, MODEL_ASSET_DIR)
            if (!target.exists() && !target.mkdirs()) return null
            for (name in assetNames) {
                context.assets.open("$MODEL_ASSET_DIR/$name").use { input ->
                    File(target, name).outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
            }
            target
        } catch (e: IOException) {
            null
        }
    }

    companion object {
        /** Directory inside `filesDir` where a runtime model may be placed. */
        const val INTERNAL_MODEL_DIR = "vosk-model"

        /** Directory inside `assets` where a bundled model may be placed. */
        const val MODEL_ASSET_DIR = "vosk-model-en-us"
    }
}