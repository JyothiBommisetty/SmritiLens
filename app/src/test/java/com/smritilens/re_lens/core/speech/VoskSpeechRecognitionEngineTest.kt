package com.smritilens.re_lens.core.speech

import com.smritilens.re_lens.core.audio.PCMChunk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoskSpeechRecognitionEngineTest {

    private fun fail(message: String): Nothing = throw AssertionError(message)

    private fun engine(sessionFactory: () -> VoskAudioRecognizer?): VoskSpeechRecognitionEngine =
        VoskSpeechRecognitionEngine(FakeModelSource()).apply {
            this.sessionFactory = sessionFactory
            flowContext = Dispatchers.Unconfined
        }

    private fun chunk(vararg samples: Short): PCMChunk =
        PCMChunk(timestamp = 0L, sampleRate = 16_000, samples = shortArrayOf(*samples))

    @Test
    fun modelUnavailable_emitsTypedError() = runBlocking {
        val engine = engine(sessionFactory = { null })

        val results = engine.recognize(flowOf(chunk(1, 2, 3))).toList()

        assertEquals(1, results.size)
        val error = results[0] as? SpeechRecognitionResult.Error ?: fail("Expected an Error result.")
        assertEquals(SpeechRecognitionException.Type.MODEL_NOT_AVAILABLE, error.error.type)
    }

    @Test
    fun emptyStream_emitsFinalAndCompletes() = runBlocking {
        val engine = engine(sessionFactory = { FakeRecognizer(finalText = "") })

        val results = engine.recognize(emptyFlow()).toList()

        assertEquals(1, results.size)
        val final = results[0] as? SpeechRecognitionResult.Final ?: fail("Expected a Final result.")
        assertEquals("", final.transcript.text)
        assertFalse(final.transcript.isPartial)
    }

    @Test
    fun partialTranscripts_areEmitted() = runBlocking {
        val engine = engine(sessionFactory = {
            FakeRecognizer(partialTextProvider = { "hello" })
        })

        val results = engine.recognize(flowOf(chunk(1), chunk(2))).toList()

        val partials = results.filterIsInstance<SpeechRecognitionResult.Partial>()
        assertTrue("Expected at least one partial transcript.", partials.isNotEmpty())
        assertTrue(partials.all { it.transcript.isPartial })
        assertEquals("hello", partials.first().transcript.text)
    }

    @Test
    fun finalTranscript_isEmittedWithConfidence() = runBlocking {
        val engine = engine(sessionFactory = {
            FakeRecognizer(
                acceptedOnChunks = setOf(1),
                acceptedText = "hello world",
                acceptedConfidence = 0.95f,
                finalText = "goodbye",
                finalConfidence = 0.8f
            )
        })

        val results = engine.recognize(flowOf(chunk(1), chunk(2))).toList()

        val finals = results.filterIsInstance<SpeechRecognitionResult.Final>()
        assertEquals(listOf("hello world", "goodbye"), finals.map { it.transcript.text })
        assertTrue(finals.all { !it.transcript.isPartial })
        assertEquals(0.95f, finals[0].transcript.confidence!!, 0.001f)
        assertEquals(0.8f, finals[1].transcript.confidence!!, 0.001f)
        assertTrue(results.none { it is SpeechRecognitionResult.Error })
    }

    @Test
    fun restartAfterStop_reusesRecognizer() = runBlocking {
        val recognizer = FakeRecognizer(finalText = "again")
        var factoryCalls = 0
        val engine = engine(sessionFactory = {
            factoryCalls++
            recognizer
        })

        engine.recognize(flowOf(chunk(1))).toList()
        engine.recognize(flowOf(chunk(2))).toList()

        assertEquals("The recognizer factory must be invoked exactly once.", 1, factoryCalls)
        assertEquals("The reused recognizer must be reset for each session.", 2, recognizer.resetCount)
    }

    private class FakeRecognizer(
        private val acceptedOnChunks: Set<Int> = emptySet(),
        private val partialTextProvider: () -> String = { "" },
        private val acceptedText: String = "",
        private val acceptedConfidence: Float? = null,
        private val finalText: String = "",
        private val finalConfidence: Float? = null
    ) : VoskAudioRecognizer {

        var resetCount = 0
        private var acceptCallCount = 0

        override fun reset() {
            resetCount++
        }

        override fun acceptWaveForm(samples: ShortArray, frameCount: Int): Boolean {
            acceptCallCount++
            return acceptedOnChunks.contains(acceptCallCount)
        }

        override fun partialResult(): Pair<String, Float?> = partialTextProvider() to null

        override fun acceptedResult(): Pair<String, Float?> = acceptedText to acceptedConfidence

        override fun finalResult(): Pair<String, Float?> = finalText to finalConfidence

        override fun close() = Unit
    }

    private class FakeModelSource : SpeechModelSource {
        override fun modelOrNull(): org.vosk.Model? = null
        override fun requireModel(): org.vosk.Model =
            throw SpeechRecognitionException(SpeechRecognitionException.Type.MODEL_NOT_AVAILABLE)
        override val sampleRate: Float = 16_000f
    }
}
