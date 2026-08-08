package com.smritilens.re_lens.feature.conversation.session

import com.smritilens.re_lens.core.speech.SpeechTranscript

/**
 * Assembles a readable transcript for display: finalized (non-partial)
 * segments accumulate, while a partial hypothesis only replaces the live tail.
 *
 * Display only — no summarization, no keyword extraction.
 */
internal class TranscriptAssembler {

    private val finalized = StringBuilder()

    /** Feeds one transcript and returns the current assembled text. */
    fun onTranscript(transcript: SpeechTranscript): String =
        if (transcript.isPartial) {
            join(finalized.toString(), transcript.text)
        } else {
            appendSegment(transcript.text)
        }

    /** Clears the finalized segments; returns the empty assembled text. */
    fun reset(): String {
        finalized.clear()
        return ""
    }

    private fun appendSegment(text: String): String {
        if (text.isNotBlank()) {
            if (finalized.isNotEmpty() &&
                !finalized.last().isWhitespace() &&
                !text.first().isWhitespace()
            ) {
                finalized.append(' ')
            }
            finalized.append(text)
        }
        return finalized.toString()
    }

    private fun join(base: String, tail: String): String {
        if (tail.isBlank()) return base
        if (base.isEmpty()) return tail
        return if (!base.last().isWhitespace() && !tail.first().isWhitespace()) {
            "$base $tail"
        } else {
            base + tail
        }
    }
}
