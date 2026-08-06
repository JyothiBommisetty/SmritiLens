package com.smritilens.re_lens.core.ai.impl

import com.smritilens.re_lens.core.ai.contracts.SummarizationEngine
import com.smritilens.re_lens.core.ai.exceptions.ModelNotAvailableError
import com.smritilens.re_lens.core.ai.models.ConversationSummary
import com.smritilens.re_lens.core.common.OperationResult
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * MediaPipe Gemma implementation of [SummarizationEngine].
 *
 * Runs the blocking `LlmInference.generateResponse` off the main thread and
 * surfaces every failure through [OperationResult]. A missing model maps to a
 * typed [ModelNotAvailableError]; an empty/unreadable transcript or an
 * inference failure maps to a generic [OperationResult.Error]. The summary is
 * always the real model output — never fabricated.
 */
@Singleton
class GemmaSummarizationEngine @Inject constructor(
    private val modelLoader: GemmaModelLoader
) : SummarizationEngine {

    override suspend fun summarize(
        transcript: String
    ): OperationResult<ConversationSummary> = withContext(Dispatchers.Default) {
        val input = transcript.trim()
        if (input.isEmpty()) {
            return@withContext OperationResult.Error(
                message = "Cannot summarize an empty transcript.",
                cause = IllegalArgumentException("Empty transcript")
            )
        }
        val llm = modelLoader.llmOrNull()
        if (llm == null) {
            return@withContext OperationResult.Error(
                message = "Gemma model is not available. Add a model to assets/" +
                    "${GemmaModelLoader.MODEL_ASSET_FILE}.",
                cause = ModelNotAvailableError("Missing Gemma model.")
            )
        }
        try {
            val response = llm.generateResponse(buildPrompt(input))
            val parsed = parseResponse(response)
            OperationResult.Success(parsed)
        } catch (e: IOException) {
            OperationResult.Error(
                message = "Summarization failed.",
                cause = e
            )
        }
    }

    private fun buildPrompt(transcript: String): String = buildString {
        append(
            "You are a helpful assistant that summarizes a conversation " +
                "transcript. Return exactly the following JSON: " +
                "{\"summary\":\"<one or two sentence summary>\",\"keyPoints\":" +
                "[\"<bullet 1>\",\"<bullet 2>\"],\"keywords\":[\"<keyword 1>\"," +
                "\"<keyword 2>\"]} and nothing else.\n\nTranscript:\n"
        )
        append(transcript)
    }

    /**
     * Extracts [ConversationSummary] from the model's JSON response. Fails
     * when the model returns content that is not parseable JSON.
     */
    private fun parseResponse(response: String): ConversationSummary {
        val jsonText = extractJsonObject(response)
            ?: throw IOException("Model returned unparseable output")
        val text = jsonText.trim()
        val summary = Regex("\"summary\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"")
            .find(text)
            ?.groupValues
            ?.get(1)
            ?.replace("\\\"", "\"")
            ?.trim()
        if (summary.isNullOrEmpty()) {
            throw IOException("Model output has no summary")
        }
        val keyPoints = extractStringArray(text, "keyPoints")
        val keywords = extractStringArray(text, "keywords")
        return ConversationSummary(
            summary = summary,
            keyPoints = keyPoints,
            keywords = keywords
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
