package com.smritilens.re_lens.core.memory

/**
 * Typed outcome of [SummarizationEngine.summarize].
 *
 * Expected failures are modelled as values (a [Failure] carrying a typed
 * [SummarizationException]) instead of exceptions, so callers never need
 * try/catch. Genuine coroutine cancellation is not caught — it propagates.
 */
sealed interface SummarizationResult {

    /** The model produced a [summary]. */
    data class Success(val summary: ConversationSummary) : SummarizationResult

    /** Summarization failed with a typed [error]. */
    data class Failure(val error: SummarizationException) : SummarizationResult
}
