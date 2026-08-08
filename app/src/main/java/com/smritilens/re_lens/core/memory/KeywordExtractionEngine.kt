package com.smritilens.re_lens.core.memory

/**
 * Extracts structured keywords from a [ConversationSummary].
 *
 * Deterministic and rule-based: the same summary always yields the same
 * [KeywordExtractionResult]. The engine is pure CPU — regex, tokenization,
 * stop-word filtering, normalization and deduplication. It involves no model,
 * no LLM, no memory creation and no persistence. Callers should invoke it off
 * the main thread.
 */
interface KeywordExtractionEngine {

    /**
     * Extracts keywords from [summary].
     *
     * @param summary the Task 4.1 [ConversationSummary]; its `title`, `summary`
     *   and `bulletPoints` are the content used
     * @return an immutable [KeywordExtractionResult], or an empty result when
     *   the text contains no significant tokens
     * @throws KeywordExtractionException with
     *   [KeywordExtractionException.Reason.INVALID_INPUT] when the summary has
     *   no text at all
     */
    fun extract(summary: ConversationSummary): KeywordExtractionResult
}
