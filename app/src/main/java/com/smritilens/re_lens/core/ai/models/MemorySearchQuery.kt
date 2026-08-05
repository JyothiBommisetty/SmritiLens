package com.smritilens.re_lens.core.ai.models

data class MemorySearchQuery(
    val query: String,
    val keywords: List<String> = emptyList(),
    val limit: Int = 20
)
