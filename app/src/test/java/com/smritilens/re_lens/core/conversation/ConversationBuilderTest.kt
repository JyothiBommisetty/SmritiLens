package com.smritilens.re_lens.core.conversation

import com.smritilens.re_lens.core.speech.SpeechTranscript
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationBuilderTest {

    private fun transcript(text: String, isPartial: Boolean) =
        SpeechTranscript(text = text, isPartial = isPartial, confidence = null, timestamp = 1L)

    private fun builder(
        conversationId: String = "conv-1",
        startTime: Long = 1_000L,
        clock: () -> Long = { 5_000L }
    ): ConversationBuilder =
        ConversationBuilder(
            conversationId = conversationId,
            startTime = startTime,
            clock = clock
        )

    @Test
    fun partialsAndFinals_areAssembledIntoArtifact() {
        val builder = builder()
        builder.accept(transcript("hello", isPartial = true))
        builder.accept(transcript("hello world", isPartial = true))
        builder.accept(transcript("hello world", isPartial = false))
        builder.accept(transcript("how", isPartial = true))
        builder.accept(transcript("how are you", isPartial = false))

        val artifact = builder.finish(durationMillis = 12_000L)

        assertEquals("conv-1", artifact.conversationId)
        assertEquals("hello world how are you", artifact.fullTranscript)
        assertEquals(listOf("hello", "hello world", "how"), artifact.partialTranscriptHistory)
        assertEquals(ConversationLanguage.ENGLISH, artifact.language)
        assertEquals(ConversationMetadata(), artifact.metadata)
    }

    @Test
    fun timing_startEndAndDuration_areRecorded() {
        val builder = builder(startTime = 10_000L, clock = { 42_000L })

        val artifact = builder.finish(durationMillis = 30_000L)

        assertEquals(10_000L, artifact.startTime)
        assertEquals(42_000L, artifact.endTime)
        assertEquals(30_000L, artifact.durationMillis)
    }

    @Test
    fun emptyConversation_producesEmptyArtifact() {
        val artifact = builder().finish(durationMillis = 0L)

        assertEquals("", artifact.fullTranscript)
        assertTrue(artifact.partialTranscriptHistory.isEmpty())
        assertEquals(0L, artifact.durationMillis)
    }

    @Test
    fun interruptedSession_keepsWhatWasCaptured() {
        val builder = builder()
        builder.accept(transcript("did you take", isPartial = true))
        builder.accept(transcript("did you take your medicine", isPartial = true))

        val artifact = builder.finish(durationMillis = 3_000L)

        assertEquals("", artifact.fullTranscript)
        assertEquals(
            listOf("did you take", "did you take your medicine"),
            artifact.partialTranscriptHistory
        )
    }

    @Test
    fun blankFinals_areIgnoredInFullTranscript() {
        val builder = builder()
        builder.accept(transcript("   ", isPartial = false))
        builder.accept(transcript("hello", isPartial = false))

        val artifact = builder.finish(durationMillis = 1L)

        assertEquals("hello", artifact.fullTranscript)
    }

    @Test
    fun finishTwice_throwsAlreadyCompleted() {
        val builder = builder()
        builder.finish(durationMillis = 1L)

        val exception = assertThrows(ConversationArtifactException::class.java) {
            builder.finish(durationMillis = 2L)
        }

        assertEquals(ConversationArtifactException.Type.ALREADY_COMPLETED, exception.type)
    }

    @Test
    fun acceptAfterFinish_throwsAlreadyCompleted() {
        val builder = builder()
        builder.finish(durationMillis = 1L)

        val exception = assertThrows(ConversationArtifactException::class.java) {
            builder.accept(transcript("too late", isPartial = false))
        }

        assertEquals(ConversationArtifactException.Type.ALREADY_COMPLETED, exception.type)
    }

    @Test
    fun finishWithNegativeDuration_throwsInvalidTiming() {
        val exception = assertThrows(ConversationArtifactException::class.java) {
            builder().finish(durationMillis = -1L)
        }

        assertEquals(ConversationArtifactException.Type.INVALID_TIMING, exception.type)
    }

    @Test
    fun customLanguageAndMetadata_areCopiedIntoArtifact() {
        val metadata = ConversationMetadata(title = "Morning chat", speaker = "Mum")
        val builder = ConversationBuilder(
            conversationId = "conv-2",
            language = ConversationLanguage.ENGLISH,
            metadata = metadata,
            startTime = 0L
        )

        val artifact = builder.finish(durationMillis = 0L)

        assertEquals("conv-2", artifact.conversationId)
        assertEquals(metadata, artifact.metadata)
        assertEquals(ConversationLanguage.ENGLISH, artifact.language)
    }
}
