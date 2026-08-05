package com.smritilens.re_lens.core.ai.contracts

import com.smritilens.re_lens.core.ai.models.ExtractedKeyword
import com.smritilens.re_lens.core.common.OperationResult

interface KeywordExtractionEngine {
    suspend fun extractKeywords(text: String): OperationResult<List<ExtractedKeyword>>
}
