package com.smritilens.re_lens.core.ai.models

data class MemorySearchResult(
    val memoryId: String,
    val summary: String,
    val relevanceScore: Float,
    val matchedKeywords: List<String>
)
