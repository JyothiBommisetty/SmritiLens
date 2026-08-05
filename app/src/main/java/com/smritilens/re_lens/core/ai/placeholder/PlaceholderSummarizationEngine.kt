package com.smritilens.re_lens.core.ai.placeholder

import com.smritilens.re_lens.core.ai.contracts.SummarizationEngine
import com.smritilens.re_lens.core.ai.models.ConversationSummary
import com.smritilens.re_lens.core.common.OperationResult

class PlaceholderSummarizationEngine : SummarizationEngine {
    override suspend fun summarize(transcript: String): OperationResult<ConversationSummary> =
        throw UnsupportedOperationException("Not implemented yet.")
}
