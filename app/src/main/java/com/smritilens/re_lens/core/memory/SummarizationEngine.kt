package com.smritilens.re_lens.core.memory

import com.smritilens.re_lens.core.conversation.ConversationArtifact

/**
 * Summarizes a completed conversation into a [ConversationSummary].
 *
 * The artifact is the only input and is never modified. The engine prepares the
 * prompt, runs on-device inference off the main thread, and returns an
 * immutable result. It performs no keyword extraction, no memory creation and
 * no persistence.
 */
interface SummarizationEngine {

    /**
     * Summarizes [artifact].
     *
     * @param artifact the completed conversation; its `fullTranscript` is the
     *   only content used
     * @return a [SummarizationResult.Success] with the immutable summary, or a
     *   typed [SummarizationResult.Failure]. Coroutine cancellation propagates.
     */
    suspend fun summarize(artifact: ConversationArtifact): SummarizationResult
}
