package com.smritilens.re_lens.core.memory

import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.conversation.ConversationLanguage
import com.smritilens.re_lens.core.conversation.ConversationMetadata
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GemmaSummarizationEngineTest {

    private fun artifact(
        fullTranscript: String = "Hello. How are you today? I am fine, thank you.",
        conversationId: String = "conv-1"
    ): ConversationArtifact = ConversationArtifact(
        conversationId = conversationId,
        startTime = 1_000L,
        endTime = 6_000L,
        durationMillis = 5_000L,
        fullTranscript = fullTranscript,
        partialTranscriptHistory = listOf("Hello."),
        language = ConversationLanguage.ENGLISH,
        metadata = ConversationMetadata(title = "Morning chat")
    )

    private fun engine(
        generator: () -> LlmTextGenerator? = { null },
        now: () -> Long = { 1_000L }
    ): GemmaSummarizationEngine =
        GemmaSummarizationEngine(FakeSummaryModelSource()).apply {
            generatorFactory = generator
            nowMillis = now
        }

    private fun jsonResponse(
        title: String = "Morning chat",
        summary: String = "A short summary.",
        bulletPoints: List<String> = listOf("Point one", "Point two")
    ): String = buildString {
        append("{\"title\":\"$title\",\"summary\":\"$summary\",\"bulletPoints\":[")
        append(bulletPoints.joinToString(",") { "\"$it\"" })
        append("]}")
    }

    private class FakeSummaryModelSource : SummaryModelSource {
        override val modelVersion: String = "test-model"
        override fun llmOrNull(): LlmInference? = null
        override fun requireLlm(): LlmInference =
            throw UnsupportedOperationException("Not used in this test.")
    }

    private class FakeGenerator(
        private val response: String,
        private val onGenerate: (String) -> Unit = {}
    ) : LlmTextGenerator {
        override fun generate(prompt: String): String {
            onGenerate(prompt)
            return response
        }
    }

    @Test
    fun modelUnavailable_returnsTypedFailure() = runBlocking {
        val result = engine(generator = { null }).summarize(artifact())

        val failure = result as? SummarizationResult.Failure
            ?: throw AssertionError("Expected a Failure result.")
        assertEquals(SummarizationException.Type.MODEL_NOT_AVAILABLE, failure.error.type)
    }

    @Test
    fun emptyConversation_returnsInvalidInput() = runBlocking {
        val result = engine().summarize(artifact(fullTranscript = ""))

        val failure = result as? SummarizationResult.Failure
            ?: throw AssertionError("Expected a Failure result.")
        assertEquals(SummarizationException.Type.INVALID_INPUT, failure.error.type)
    }

    @Test
    fun blankTranscript_returnsInvalidInput() = runBlocking {
        val result = engine().summarize(artifact(fullTranscript = "  \n\t "))

        val failure = result as? SummarizationResult.Failure
            ?: throw AssertionError("Expected a Failure result.")
        assertEquals(SummarizationException.Type.INVALID_INPUT, failure.error.type)
    }

    @Test
    fun normalConversation_returnsSummaryWithAllFields() = runBlocking {
        var receivedPrompt = ""
        val result = engine(
            generator = { FakeGenerator(jsonResponse()) { receivedPrompt = it } }
        ).summarize(artifact(fullTranscript = "Hello world."))

        val success = result as? SummarizationResult.Success
            ?: throw AssertionError("Expected a Success result: ${(result as? SummarizationResult.Failure)?.error}")
        assertEquals("Morning chat", success.summary.title)
        assertEquals("A short summary.", success.summary.summary)
        assertEquals(listOf("Point one", "Point two"), success.summary.bulletPoints)
        assertEquals(1_000L, success.summary.generatedAt)
        assertEquals("test-model", success.summary.modelVersion)
        assertTrue("Prompt must carry the transcript.", receivedPrompt.contains("Hello world."))
    }

    @Test
    fun timing_startAndEnd_areRecorded() = runBlocking {
        var now = 1_000L
        val engine = engine(
            generator = { FakeGenerator(jsonResponse()) { now = 2_500L } },
            now = { now }
        )

        val result = engine.summarize(artifact())

        val success = result as? SummarizationResult.Success
            ?: throw AssertionError("Expected a Success result.")
        assertEquals(2_500L, success.summary.generatedAt)
        assertEquals(1_500L, success.summary.processingTimeMillis)
    }

    @Test
    fun longConversation_returnsSummaryAndPromptCarriesTranscript() = runBlocking {
        val longTranscript = buildString {
            repeat(400) { append("The patient mentions visiting the garden today. ") }
        }
        var receivedPrompt = ""
        val engine = engine(
            generator = { FakeGenerator(jsonResponse()) { receivedPrompt = it } }
        )

        val result = engine.summarize(artifact(fullTranscript = longTranscript))

        val success = result as? SummarizationResult.Success
            ?: throw AssertionError("Expected a Success result.")
        assertEquals("Morning chat", success.summary.title)
        assertTrue(
            "Prompt must carry the full transcript.",
            receivedPrompt.contains(longTranscript.substring(0, 120))
        )
    }

    @Test
    fun modelLoadFailure_returnsTypedFailure() = runBlocking {
        val engine = engine(
            generator = {
                throw SummarizationException(
                    SummarizationException.Type.MODEL_LOAD_FAILURE,
                    "The Gemma model is corrupt."
                )
            }
        )

        val result = engine.summarize(artifact())

        val failure = result as? SummarizationResult.Failure
            ?: throw AssertionError("Expected a Failure result.")
        assertEquals(SummarizationException.Type.MODEL_LOAD_FAILURE, failure.error.type)
    }

    @Test
    fun unparseableOutput_returnsParseFailure() = runBlocking {
        val engine = engine(generator = { FakeGenerator("sorry, no json here") })

        val result = engine.summarize(artifact())

        val failure = result as? SummarizationResult.Failure
            ?: throw AssertionError("Expected a Failure result.")
        assertEquals(SummarizationException.Type.PARSE_FAILURE, failure.error.type)
    }

    @Test
    fun missingTitleOrSummary_returnsParseFailure() = runBlocking {
        val engine = engine(
            generator = { FakeGenerator("{\"bulletPoints\":[\"a\"]}") }
        )

        val result = engine.summarize(artifact())

        val failure = result as? SummarizationResult.Failure
            ?: throw AssertionError("Expected a Failure result.")
        assertEquals(SummarizationException.Type.PARSE_FAILURE, failure.error.type)
    }

    @Test
    fun inferenceFailure_returnsTypedFailure() = runBlocking {
        val engine = engine(
            generator = { FakeGenerator("") { throw IOException("native crash") } }
        )

        val result = engine.summarize(artifact())

        val failure = result as? SummarizationResult.Failure
            ?: throw AssertionError("Expected a Failure result.")
        assertEquals(SummarizationException.Type.INFERENCE_FAILURE, failure.error.type)
    }

    @Test
    fun interruptedInference_propagatesCancellation() = runBlocking {
        val engine = engine(
            generator = { FakeGenerator("") { throw CancellationException("cancelled") } }
        )

        try {
            engine.summarize(artifact())
            throw AssertionError("Expected CancellationException to propagate.")
        } catch (e: CancellationException) {
            // Interruption must not be swallowed into a Failure result.
        }
    }
}
