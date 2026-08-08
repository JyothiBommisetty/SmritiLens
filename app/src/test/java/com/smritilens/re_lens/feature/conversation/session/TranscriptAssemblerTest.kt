package com.smritilens.re_lens.feature.conversation.session

import com.smritilens.re_lens.core.speech.SpeechTranscript
import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptAssemblerTest {

    private fun partial(text: String) =
        SpeechTranscript(text = text, isPartial = true, confidence = null, timestamp = 1L)

    private fun final(text: String) =
        SpeechTranscript(text = text, isPartial = false, confidence = 0.9f, timestamp = 2L)

    @Test
    fun finals_accumulateWithSingleSpaces() {
        val assembler = TranscriptAssembler()

        assertEquals("hello", assembler.onTranscript(final("hello")))
        assertEquals("hello world", assembler.onTranscript(final("world")))
    }

    @Test
    fun partial_replacesTailWithoutMutatingFinals() {
        val assembler = TranscriptAssembler()

        assertEquals("hello worl", assembler.onTranscript(partial("hello worl")))
        assertEquals("hello world", assembler.onTranscript(final("hello world")))
        assertEquals("hello world good", assembler.onTranscript(partial("good")))
        assertEquals("hello world good morning", assembler.onTranscript(partial("good morning")))
        assertEquals("hello world good morning", assembler.onTranscript(final("good morning")))
    }

    @Test
    fun blankTranscripts_areIgnored() {
        val assembler = TranscriptAssembler()

        assertEquals("", assembler.onTranscript(final("")))
        assertEquals("", assembler.onTranscript(partial("   ")))
        assertEquals("hello", assembler.onTranscript(final("hello")))
        assertEquals("hello", assembler.onTranscript(final("")))
    }

    @Test
    fun reset_clearsAccumulatedText() {
        val assembler = TranscriptAssembler()

        assembler.onTranscript(final("hello"))
        assertEquals("", assembler.reset())
        assertEquals("new", assembler.onTranscript(final("new")))
    }
}
