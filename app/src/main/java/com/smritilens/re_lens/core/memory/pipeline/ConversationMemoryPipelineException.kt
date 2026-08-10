package com.smritilens.re_lens.core.memory.pipeline

/**
 * Typed failure of [ConversationMemoryPipeline.process].
 *
 * [stage] identifies the stage in which the pipeline stopped and [cause] (when
 * present) carries the original failure from that stage. Genuine coroutine
 * cancellation is never wrapped into this type — it propagates unchanged.
 *
 * @property stage the failing orchestration stage
 * @property message optional human-readable message
 * @property cause the original failure from the failed stage, or `null`
 */
class ConversationMemoryPipelineException(
    val stage: Stage,
    message: String? = null,
    cause: Throwable? = null
) : Exception(message, cause) {

    enum class Stage {
        /** [com.smritilens.re_lens.core.memory.SummarizationEngine] returned a `Failure`. */
        SUMMARIZATION,

        /** [com.smritilens.re_lens.core.memory.KeywordExtractionEngine] threw. */
        KEYWORD_EXTRACTION,

        /** [com.smritilens.re_lens.core.memory.builder.MemoryBuilder] returned a `Failure`. */
        MEMORY_BUILD,

        /** [com.smritilens.re_lens.domain.repository.MemoryRepository.insert] threw. */
        PERSISTENCE
    }
}