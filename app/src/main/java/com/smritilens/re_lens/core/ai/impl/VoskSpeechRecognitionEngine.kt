package com.smritilens.re_lens.core.ai.impl

import com.smritilens.re_lens.core.ai.contracts.SpeechRecognitionEngine
import com.smritilens.re_lens.core.ai.exceptions.ModelNotAvailableError
import com.smritilens.re_lens.core.ai.models.SpeechTranscript
import com.smritilens.re_lens.core.common.OperationResult
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.vosk.Recognizer

/**
 * TensorFlow-free, on-device speech-to-text via Vosk.
 *
 * Runs the blocking transcription off the main thread and surfaces every
 * failure through [OperationResult]. A missing model maps to a typed
 * [ModelNotAvailableError]; an unreadable audio file or a transcription error
 * maps to a generic [OperationResult.Error]. Transcripts are always the real
 * Vosk result — never fabricated.
 */
@Singleton
class VoskSpeechRecognitionEngine @Inject constructor(
    private val modelLoader: SpeechModelLoader
) : SpeechRecognitionEngine {

    override suspend fun recognizeSpeech(
        audioFilePath: String
    ): OperationResult<SpeechTranscript> = withContext(Dispatchers.Default) {
        val model = modelLoader.modelOrNull()
        if (model == null) {
            return@withContext OperationResult.Error(
                message = "Vosk speech model is not available. Add a model to " +
                    "${SpeechModelLoader.MODEL_ASSET_DIR} or " +
                    "${SpeechModelLoader.INTERNAL_MODEL_DIR}.",
                cause = ModelNotAvailableError("Missing Vosk speech model.")
            )
        }
        val audio = readPcm16Mono(audioFilePath)
            ?: return@withContext OperationResult.Error(
                message = "Could not read the audio file as 16 kHz mono PCM.",
                cause = IOException("Unreadable audio: $audioFilePath")
            )
        try {
            Recognizer(model, modelLoader.sampleRate).use { recognizer ->
                var offset = 0
                while (offset < audio.size) {
                    val length = minOf(ChunkSize, audio.size - offset)
                    val chunk = audio.copyOfRange(offset, offset + length)
                    // Partial hypotheses are available via getPartialResult().
                    recognizer.acceptWaveForm(chunk, length)
                    offset += length
                }
                val text = extractText(recognizer.finalResult)
                OperationResult.Success(
                    SpeechTranscript(
                        text = text,
                        confidence = null,
                        isFinal = true
                    )
                )
            }
        } catch (e: Exception) {
            OperationResult.Error(
                message = "Speech recognition failed.",
                cause = e
            )
        }
    }

    private fun extractText(json: String): String = try {
        JSONObject(json).optString("text").trim()
    } catch (e: Exception) {
        ""
    }

    /**
     * Reads the audio file as raw 16-bit PCM samples at 16 kHz mono. Supports
     * plain PCM and WAV (RIFF) containers by stripping a WAV header when
     * present. Returns `null` when the file cannot be read.
     */
    private fun readPcm16Mono(path: String): ByteArray? {
        return try {
            val bytes = File(path).readBytes()
            if (isWav(bytes)) stripWavHeader(bytes) else bytes
        } catch (e: IOException) {
            null
        }
    }

    private fun isWav(bytes: ByteArray): Boolean =
        bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()

    /** Removes the standard 44-byte RIFF/WAVE header. */
    private fun stripWavHeader(bytes: ByteArray): ByteArray {
        val dataOffset = 44.coerceAtMost(bytes.size)
        return bytes.copyOfRange(dataOffset, bytes.size)
    }

    private companion object {
        const val ChunkSize = 8192
    }
}