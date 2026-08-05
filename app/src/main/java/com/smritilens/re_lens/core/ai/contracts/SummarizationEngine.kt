package com.smritilens.re_lens.core.ai.contracts

import com.smritilens.re_lens.core.ai.models.ConversationSummary
import com.smritilens.re_lens.core.common.OperationResult

interface SummarizationEngine {
    suspend fun summarize(transcript: String): OperationResult<ConversationSummary>
}
