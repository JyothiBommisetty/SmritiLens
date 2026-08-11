package com.smritilens.re_lens.core.provisioning

import android.content.Context
import com.smritilens.re_lens.core.ai.impl.FaceModelLoader
import com.smritilens.re_lens.core.memory.SummaryModelLoader
import com.smritilens.re_lens.core.speech.SpeechModelLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reports the provisioning status of every on-device AI model.
 *
 * Status is derived from the file system (where each loader looks) plus each
 * loader's cached native instance — no native runtime is created just to
 * answer a status query, so calling [snapshot] is cheap and side-effect free.
 */
@Singleton
class ModelStatusProvider @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val speechModelLoader: SpeechModelLoader,
    private val summaryModelLoader: SummaryModelLoader,
    private val faceModelLoader: FaceModelLoader
) {

    /** Status of all three models, in a stable order. */
    fun snapshot(): List<ModelStatusItem> = listOf(
        speechStatus(),
        summaryStatus(),
        faceStatus()
    )

    private fun speechStatus(): ModelStatusItem {
        val internal = File(context.filesDir, SpeechModelLoader.INTERNAL_MODEL_DIR)
        return item(
            id = "speech",
            displayName = "Speech recognition (Vosk)",
            isConfigured = internal.isDirectory ||
                assetDirectoryPresent(SpeechModelLoader.MODEL_ASSET_DIR),
            isInvalid = internal.isDirectory && directoryEmpty(internal),
            isLoaded = speechModelLoader.isLoaded(),
            location = "${internal.path} (or assets/${SpeechModelLoader.MODEL_ASSET_DIR})",
            missingMessage = "Add ${SpeechModelLoader.MODEL_ASSET_DIR} to assets or " +
                "place a model directory at filesDir/${SpeechModelLoader.INTERNAL_MODEL_DIR}.",
            invalidMessage = "A Vosk model directory exists at " +
                "filesDir/${SpeechModelLoader.INTERNAL_MODEL_DIR} but it is empty."
        )
    }

    private fun summaryStatus(): ModelStatusItem {
        val internal = File(context.filesDir, SummaryModelLoader.INTERNAL_MODEL_FILE)
        return item(
            id = "summary",
            displayName = "Conversation summaries (Gemma)",
            isConfigured = internal.isFile ||
                assetFilePresent(SummaryModelLoader.MODEL_ASSET_FILE),
            isInvalid = internal.isFile && internal.length() == 0L,
            isLoaded = summaryModelLoader.isLoaded(),
            location = "${internal.path} (or assets/${SummaryModelLoader.MODEL_ASSET_FILE})",
            missingMessage = "Add ${SummaryModelLoader.MODEL_ASSET_FILE} to assets or " +
                "place a model at filesDir/${SummaryModelLoader.INTERNAL_MODEL_FILE}.",
            invalidMessage = "A Gemma model file exists at " +
                "filesDir/${SummaryModelLoader.INTERNAL_MODEL_FILE} but it is empty."
        )
    }

    private fun faceStatus(): ModelStatusItem {
        val internal = File(context.filesDir, FaceModelLoader.INTERNAL_MODEL_FILE)
        return item(
            id = "face",
            displayName = "Face recognition (FaceNet)",
            isConfigured = internal.isFile ||
                assetFilePresent(FaceModelLoader.MODEL_ASSET_FILE),
            isInvalid = internal.isFile && internal.length() == 0L,
            isLoaded = faceModelLoader.isLoaded(),
            location = "${internal.path} (or assets/${FaceModelLoader.MODEL_ASSET_FILE})",
            missingMessage = "Add ${FaceModelLoader.MODEL_ASSET_FILE} to assets or " +
                "place a model at filesDir/${FaceModelLoader.INTERNAL_MODEL_FILE}.",
            invalidMessage = "A FaceNet model file exists at " +
                "filesDir/${FaceModelLoader.INTERNAL_MODEL_FILE} but it is empty."
        )
    }

    private fun item(
        id: String,
        displayName: String,
        isConfigured: Boolean,
        isInvalid: Boolean,
        isLoaded: Boolean,
        location: String,
        missingMessage: String,
        invalidMessage: String
    ): ModelStatusItem {
        val status = ModelStatusEvaluator.resolve(isConfigured, isInvalid, isLoaded)
        val message = when (status) {
            ModelStatus.MISSING -> missingMessage
            ModelStatus.INVALID -> invalidMessage
            ModelStatus.AVAILABLE -> "Found a model. It will load on first use."
            ModelStatus.LOADING -> "Provisioning in progress."
            ModelStatus.READY -> "Model loaded and ready to use."
        }
        return ModelStatusItem(
            id = id,
            displayName = displayName,
            status = status,
            message = message,
            location = location
        )
    }

    private fun assetDirectoryPresent(assetDirectory: String): Boolean =
        !context.assets.list(assetDirectory).isNullOrEmpty()

    private fun assetFilePresent(assetFile: String): Boolean = try {
        context.assets.open(assetFile).use { true }
    } catch (e: IOException) {
        false
    }

    private fun directoryEmpty(directory: File): Boolean =
        directory.listFiles()?.isEmpty() ?: true
}
