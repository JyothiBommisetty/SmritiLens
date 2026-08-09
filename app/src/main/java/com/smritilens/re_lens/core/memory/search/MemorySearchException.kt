package com.smritilens.re_lens.core.memory.search

import java.time.LocalDate

/**
 * Typed failure raised by [MemorySearchEngine.search] for invalid input.
 *
 * Expected validation failures are represented by the sealed subtypes instead
 * of a generic exception, so callers can handle them without string matching.
 */
sealed class MemorySearchException(message: String) : Exception(message) {

    /** `startDate` is strictly after `endDate`; the range is unsatisfiable. */
    class InvalidDateRange(
        val startDate: LocalDate,
        val endDate: LocalDate
    ) : MemorySearchException(
        "Invalid date range: startDate ($startDate) is after endDate ($endDate)."
    )

    /** `limit` must be `>= 1` (or `null` for no cap). */
    class InvalidLimit(
        val limit: Int
    ) : MemorySearchException(
        "Invalid limit: expected null or a value >= 1, but was $limit."
    )
}