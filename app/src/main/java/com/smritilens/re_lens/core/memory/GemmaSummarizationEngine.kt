package com.smritilens.re_lens.core.memory

import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.smritilens.re_lens.core.conversation.ConversationArtifact
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * MediaPipe Gemma implementation of [SummarizationEngine].
 *
 * The engine accepts a [ConversationArtifact], builds the prompt internally,
 * runs the blocking `LlmInference.generateResponse` off the main thread, and
 * returns an immutable [ConversationSummary] — it never modifies the artifact,
 * saves anything, extracts keywords or builds memories.
 *
 * Threading: the whole call runs on [Dispatchers.Default], so no Gemma call
 * happens on the main thread. The model instance is reused for the process
 * lifetime ([SummaryModelSource.llmOrNull] is called once and cached by the
 * loader).
 *
 * Testability: the MediaPipe interaction lives behind the internal
 * [LlmTextGenerator] abstraction and [generatorFactory], so the engine's
 * prompt/parse logic can be exercised in pure-JVM tests without the native
 * library. [nowMillis] is the clock seam for [ConversationSummary.generatedAt]
 * and `processingTimeMillis`. Future streaming summaries can slot into
 * [LlmTextGenerator] (e.g. via `LlmInference.generateResponseAsync`) without
 * changing the engine's contract.
 */
@Singleton
class GemmaSummarizationEngine @Inject constructor(
    private val modelSource: SummaryModelSource
) : SummarizationEngine {

    /**
     * Test seam: supplies the LLM text generator for one summary. Returns
     * `null` when no model is available.
     */
    internal var generatorFactory: () -> LlmTextGenerator? = {
        modelSource.llmOrNull()?.let { MediaPipeLlmGenerator(it) }
    }

    /** Test seam: wall clock backing [ConversationSummary.generatedAt] and timing. */
    internal var nowMillis: () -> Long = { System.currentTimeMillis() }

    override suspend fun summarize(artifact: ConversationArtifact): SummarizationResult =
        withContext(Dispatchers.Default) {
            val input = artifact.fullTranscript.trim()
            if (input.isEmpty()) {
                return@withContext SummarizationResult.Failure(
                    SummarizationException(
                        SummarizationException.Type.INVALID_INPUT,
                        "Cannot summarize an empty conversation."
                    )
                )
            }
            val generator = try {
                generatorFactory()
            } catch (e: SummarizationException) {
                return@withContext SummarizationResult.Failure(e)
            }
            if (generator == null) {
                return@withContext SummarizationResult.Failure(
                    SummarizationException(
                        SummarizationException.Type.MODEL_NOT_AVAILABLE,
                        "Gemma model is not available. Add " +
                            "${SummaryModelLoader.MODEL_ASSET_FILE} to assets or place " +
                            "a model at ${SummaryModelLoader.INTERNAL_MODEL_FILE}."
                    )
                )
            }
            val startedAt = nowMillis()
            try {
                val response = generator.generate(buildPrompt(input))
                val parsed = parseResponse(response)
                val finishedAt = nowMillis()
                SummarizationResult.Success(
                    ConversationSummary(
                        title = parsed.title,
                        summary = parsed.summary,
                        bulletPoints = parsed.bulletPoints,
                        generatedAt = finishedAt,
                        processingTimeMillis = (finishedAt - startedAt).coerceAtLeast(0L),
                        modelVersion = modelSource.modelVersion
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: SummarizationException) {
                SummarizationResult.Failure(e)
            } catch (e: IOException) {
                SummarizationResult.Failure(
                    SummarizationException(
                        SummarizationException.Type.INFERENCE_FAILURE,
                        "Summarization failed.",
                        e
                    )
                )
            } catch (e: Exception) {
                SummarizationResult.Failure(
                    SummarizationException(
                        SummarizationException.Type.INFERENCE_FAILURE,
                        "Summarization failed.",
                        e
                    )
                )
            }
        }

    private fun buildPrompt(transcript: String): String = buildString {
        append(
            "You are a helpful assistant that summarizes a conversation transcript " +
                "for a person with memory loss. Return exactly the following JSON " +
                "and nothing else: {\"title\":\"<short title>\",\"summary\":\"" +
                "<two or three sentence summary>\",\"bulletPoints\":[\"<point 1>\"," +
                "\"<point 2>\"]}.\n\nTranscript:\n"
        )
        append(transcript)
    }

    /** Parses the model's JSON response into a [ParsedSummary]. */
    private fun parseResponse(response: String): ParsedSummary {
        val jsonText = extractJsonObject(response)
            ?: throw SummarizationException(
                SummarizationException.Type.PARSE_FAILURE,
                "Model returned unparseable output."
            )
        val text = jsonText.trim()
        val title = extractString(text, "title")
        val summary = extractString(text, "summary")
        if (title.isEmpty() || summary.isEmpty()) {
            throw SummarizationException(
                SummarizationException.Type.PARSE_FAILURE,
                "Model output has no title or summary."
            )
        }
        return ParsedSummary(
            title = title,
            summary = summary,
            bulletPoints = extractStringArray(text, "bulletPoints")
        )
    }

    /** Returns the outermost `{ ... }` block of the response, if any. */
    private fun extractJsonObject(response: String): String? {
        val start = response.indexOf('{')
        if (start < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until response.length) {
            val c = response[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return response.substring(start, i + 1)
                }
            }
        }
        return null
    }

    /** Extracts a single JSON string field, unescaping `\"`. */
    private fun extractString(text: String, name: String): String =
        Regex("\"$name\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
            .find(text)
            ?.groupValues
            ?.get(1)
            ?.replace("\\\"", "\"")
            ?.trim()
            ?: ""

    /** Extracts a JSON string array field. */
    private fun extractStringArray(text: String, name: String): List<String> {
        val match = Regex("\"$name\"\\s*:\\s*\\[((?:[^\\[\\]]*))]").find(text)
            ?: return emptyList()
        val body = match.groupValues[1]
        return Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(body)
            .map { it.groupValues[1].replace("\\\"", "\"").trim() }
            .filter { it.isNotEmpty() }
            .toList()
    }
}

/** Narrow, JVM-testable view of the LLM text generator. */
internal fun interface LlmTextGenerator {
    fun generate(prompt: String): String
}

/** Production [LlmTextGenerator] wrapping the MediaPipe [LlmInference] task. */
internal class MediaPipeLlmGenerator(
    private val llm: LlmInference
) : LlmTextGenerator {
    override fun generate(prompt: String): String = llm.generateResponse(prompt)
}

/** Parsed portion of the model output, before the engine stamps timing/version. */
private data class ParsedSummary(
    val title: String,
    val summary: String,
    val bulletPoints: List<String>
)
