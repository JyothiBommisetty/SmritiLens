package com.smritilens.re_lens.core.ai.models

data class SpeechTranscript(
    val text: String,
    val confidence: Float?,
    val isFinal: Boolean
)
