package com.smritilens.re_lens.core.ai.models

data class ConversationSummary(
    val summary: String,
    val keyPoints: List<String>,
    val keywords: List<String>
)
