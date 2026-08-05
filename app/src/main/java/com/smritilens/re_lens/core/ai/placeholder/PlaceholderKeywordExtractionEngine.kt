package com.smritilens.re_lens.core.ai.placeholder

import com.smritilens.re_lens.core.ai.contracts.KeywordExtractionEngine
import com.smritilens.re_lens.core.ai.models.ExtractedKeyword
import com.smritilens.re_lens.core.common.OperationResult

class PlaceholderKeywordExtractionEngine : KeywordExtractionEngine {
    override suspend fun extractKeywords(text: String): OperationResult<List<ExtractedKeyword>> =
        throw UnsupportedOperationException("Not implemented yet.")
}
