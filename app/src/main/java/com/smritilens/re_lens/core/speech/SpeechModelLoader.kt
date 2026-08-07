package com.smritilens.re_lens.core.speech

import android.content.Context
import com.smritilens.re_lens.core.audio.AudioConfiguration
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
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

    private fun copyAssetModelOrNull(): File? {
        return try {
            val target = File(context.filesDir, MODEL_ASSET_DIR)
            if (!copyAssetTree(MODEL_ASSET_DIR, target)) null else target
        } catch (e: IOException) {
            null
        }
    }

    /**
     * Recursively copies the asset directory tree rooted at [assetPath] into
     * [target]. Returns `true` when at least one file was copied.
     */
    private fun copyAssetTree(assetPath: String, target: File): Boolean {
        val names = context.assets.list(assetPath) ?: return false
        if (names.isEmpty()) return false
        target.mkdirs()
        var copiedAny = false
        for (name in names) {
            val childAssetPath = "$assetPath/$name"
            val childTarget = File(target, name)
            val childEntries = context.assets.list(childAssetPath)
            if (childEntries != null && childEntries.isNotEmpty()) {
                if (copyAssetTree(childAssetPath, childTarget)) copiedAny = true
            } else {
                context.assets.open(childAssetPath).use { input ->
                    childTarget.outputStream().use { output -> input.copyTo(output) }
                }
                copiedAny = true
            }
        }
        return copiedAny
    }

    companion object {
        /** Directory inside `filesDir` where a runtime model may be placed. */
        const val INTERNAL_MODEL_DIR = "vosk-model"

        /** Directory inside `assets` where a bundled model may be placed. */
        const val MODEL_ASSET_DIR = "vosk-model-en-us"
    }
}
