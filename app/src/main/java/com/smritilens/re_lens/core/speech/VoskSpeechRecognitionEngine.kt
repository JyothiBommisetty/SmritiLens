package com.smritilens.re_lens.core.speech

import com.smritilens.re_lens.core.audio.PCMChunk
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer

/**
 * Vosk-backed [SpeechRecognitionEngine].
 *
 * Each collection of [recognize] is one recognition session. The engine
 * subscribes to the incoming [PCMChunk] flow, feeds every chunk straight into
 * a reused [org.vosk.Recognizer], emits [SpeechRecognitionResult.Partial]
 * hypotheses as audio arrives, emits a [SpeechRecognitionResult.Final] per
 * completed utterance plus one end-of-stream final, and never buffers audio
 * itself.
 *
 * Threading: the whole session runs on [flowContext] (a background dispatcher
 * by default), so no Vosk call happens on the main thread. Sessions are
 * serialized with a [Mutex] because the shared recognizer is not
 * thread-safe. The recognizer (and the model behind it) is created once and
 * reused; [org.vosk.Recognizer.reset] clears it before each session.
 *
 * Testability: the Vosk-native interaction lives behind the internal
 * [VoskAudioRecognizer] abstraction and [sessionFactory], so the engine's
 * flow logic can be exercised in pure-JVM tests without the native library.
 */
@Singleton
class VoskSpeechRecognitionEngine @Inject constructor(
    private val modelSource: SpeechModelSource
) : SpeechRecognitionEngine {

    private val sessionMutex = Mutex()

    /**
     * Lazily-created recognizer, reused across sessions. Created from the
     * model source on first use, so the model is never reloaded.
     */
    private var sessionCache: VoskAudioRecognizer? = null

    /**
     * Test seam: produces the recognizer for a session. Returns `null` when no
     * model is available. Override in tests to avoid the native library.
     */
    internal var sessionFactory: () -> VoskAudioRecognizer? = {
        modelSource.modelOrNull()?.let { model ->
            try {
                RealRecognizerSession(model, modelSource.sampleRate)
            } catch (e: Exception) {
                throw SpeechRecognitionException(
                    SpeechRecognitionException.Type.MODEL_LOAD_FAILURE,
                    "Could not create the Vosk recognizer.",
                    e
                )
            }
        }
    }

    /** Test seam: dispatcher on which the recognition session runs. */
    internal var flowContext: CoroutineContext = Dispatchers.Default

    override fun recognize(audio: Flow<PCMChunk>): Flow<SpeechRecognitionResult> =
        flow {
            sessionMutex.withLock {
                val session = sessionCache ?: try {
                    sessionFactory().also { sessionCache = it }
                } catch (e: SpeechRecognitionException) {
                    emit(SpeechRecognitionResult.Error(e))
                    return@flow
                }
                if (session == null) {
                    emit(SpeechRecognitionResult.Error(modelNotAvailable()))
                    return@flow
                }
                runSession(session, audio)
            }
        }.flowOn(flowContext)

    private suspend fun FlowCollector<SpeechRecognitionResult>.runSession(
        session: VoskAudioRecognizer,
        audio: Flow<PCMChunk>
    ) {
        try {
            session.reset()
            var lastPartialText = ""
            audio.collect { chunk ->
                if (session.acceptWaveForm(chunk.samples, chunk.samples.size)) {
                    val (text, confidence) = session.acceptedResult()
                    emit(
                        SpeechRecognitionResult.Final(
                            SpeechTranscript(
                                text = text,
                                isPartial = false,
                                confidence = confidence,
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    )
                    lastPartialText = ""
                } else {
                    val (text, _) = session.partialResult()
                    if (text.isNotBlank() && text != lastPartialText) {
                        emit(
                            SpeechRecognitionResult.Partial(
                                SpeechTranscript(
                                    text = text,
                                    isPartial = true,
                                    confidence = null,
                                    timestamp = System.currentTimeMillis()
                                )
                            )
                        )
                        lastPartialText = text
                    }
                }
            }
            val (finalText, finalConfidence) = session.finalResult()
            emit(
                SpeechRecognitionResult.Final(
                    SpeechTranscript(
                        text = finalText,
                        isPartial = false,
                        confidence = finalConfidence,
                        timestamp = System.currentTimeMillis()
                    )
                )
            )
        } catch (e: SpeechRecognitionException) {
            emit(SpeechRecognitionResult.Error(e))
        } catch (e: Exception) {
            emit(
                SpeechRecognitionResult.Error(
                    SpeechRecognitionException(
                        SpeechRecognitionException.Type.INFERENCE_FAILURE,
                        "Speech recognition failed.",
                        e
                    )
                )
            )
        }
    }

    private fun modelNotAvailable() = SpeechRecognitionException(
        SpeechRecognitionException.Type.MODEL_NOT_AVAILABLE,
        "Vosk model is not available. Add ${SpeechModelLoader.MODEL_ASSET_DIR} " +
            "to assets or place a model at ${SpeechModelLoader.INTERNAL_MODEL_DIR}."
    )
}

/**
 * Narrow, JVM-testable view of a Vosk recognizer session. The real
 * implementation ([RealRecognizerSession]) wraps `org.vosk.Recognizer`; tests
 * substitute a fake.
 */
internal interface VoskAudioRecognizer : AutoCloseable {

    /** Clears the recognizer to its initial state for a new session. */
    fun reset()

    /**
     * Feeds one PCM chunk. Returns `true` when an utterance was completed (its
     * final transcript is then available via [acceptedResult]).
     *
     * @param samples mono 16-bit PCM samples
     * @param frameCount number of samples to consume
     */
    fun acceptWaveForm(samples: ShortArray, frameCount: Int): Boolean

    /** Live hypothesis while an utterance is still in progress. */
    fun partialResult(): Pair<String, Float?>

    /** Final transcript of the just-completed utterance. */
    fun acceptedResult(): Pair<String, Float?>

    /** End-of-stream final transcript of any remaining audio. */
    fun finalResult(): Pair<String, Float?>
}

/**
 * Production [VoskAudioRecognizer] wrapping `org.vosk.Recognizer` and the Vosk
 * model. Parses Vosk's JSON results into `(text, averageConfidence)` pairs;
 * per-word confidence (via `setWords(true)`) is averaged when present.
 */
internal class RealRecognizerSession(
    model: Model,
    sampleRate: Float
) : VoskAudioRecognizer {

    private val recognizer = Recognizer(model, sampleRate).apply {
        setWords(true)
    }

    override fun reset() = recognizer.reset()

    override fun acceptWaveForm(samples: ShortArray, frameCount: Int): Boolean =
        recognizer.acceptWaveForm(samples, frameCount)

    override fun partialResult(): Pair<String, Float?> = parse(recognizer.partialResult)

    override fun acceptedResult(): Pair<String, Float?> = parse(recognizer.result)

    override fun finalResult(): Pair<String, Float?> = parse(recognizer.finalResult)

    override fun close() = recognizer.close()

    /** Extracts `text` and the average per-word `conf` from a Vosk JSON result. */
    private fun parse(json: String): Pair<String, Float?> = try {
        val jsonObject = JSONObject(json)
        val text = jsonObject.optString("text").trim()
        val words = jsonObject.optJSONArray("result")
        val confidence = if (words != null && words.length() > 0) {
            var sum = 0.0
            var count = 0
            for (index in 0 until words.length()) {
                val conf = words.optJSONObject(index)?.optDouble("conf")
                if (conf != null && !conf.isNaN()) {
                    sum += conf
                    count++
                }
            }
            if (count > 0) (sum / count).toFloat() else null
        } else {
            null
        }
        text to confidence
    } catch (e: Exception) {
        "" to null
    }
}
