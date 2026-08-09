package com.smritilens.re_lens.core.memory.search

import java.time.LocalDate

/**
 * Immutable, deterministic query for [MemorySearchEngine.search].
 *
 * Every filter is optional; when a filter is absent it does not constrain the
 * search. Present filters are combined with AND.
 *
 * @property textQuery free text, matched case-insensitively and after
 *   whitespace normalization against the stored summary, keyword terms and
 *   person. Every whitespace-separated token must match at least
 *   one of those fields.
 * @property personId exact person id; only memories belonging to this person
 *   are considered.
 * @property startDate inclusive lower bound on the memory day (from its
 *   [java.time.LocalDateTime]).
 * @property endDate inclusive upper bound on the memory day.
 * @property keywords each supplied keyword must appear verbatim (after the
 *   same case normalization) among the memory's stored keyword terms. No
 *   partial/substring matching for this filter.
 * @property limit maximum number of ranked results to return, `null` for no
 *   cap. Applied after ranking.
 */
data class MemorySearchQuery(
    val textQuery: String? = null,
    val personId: String? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val keywords: List<String> = emptyList(),
    val limit: Int? = null
)