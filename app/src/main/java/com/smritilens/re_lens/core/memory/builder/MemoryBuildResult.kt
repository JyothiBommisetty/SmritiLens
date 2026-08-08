package com.smritilens.re_lens.core.memory.builder

/**
 * Typed outcome of [MemoryBuilder.build].
 *
 * Expected failures are modelled as values (a [Failure] carrying a typed
 * [MemoryBuildException]) instead of exceptions, so callers never need
 * try/catch.
 */
sealed interface MemoryBuildResult {

    /** The builder produced a [draft]. */
    data class Success(val draft: MemoryDraft) : MemoryBuildResult

    /** The builder rejected the input with a typed [error]. */
    data class Failure(val error: MemoryBuildException) : MemoryBuildResult
}
