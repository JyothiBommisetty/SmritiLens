package com.smritilens.re_lens.core.memory.search

import com.smritilens.re_lens.data.local.entity.MemoryEntity
import com.smritilens.re_lens.domain.repository.MemoryRepository
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Production [MemorySearchEngine].
 *
 * Reads exclusively through [MemoryRepository] (never the DAO) and never
 * mutates memory. The only repository-side filter used is the existing
 * `observeByPersonId` path; everything else is filtered in memory because the
 * authoritative repository contract exposes no server-side text/keyword/date
 * filters (documented limitation — the DAO is deliberately bypassed by this
 * engine, so no database-level filtering is possible for those dimensions).
 *
 * ## Matching (all case-insensitive, whitespace-normalized)
 *
 * - **Text query** is split into whitespace tokens. Every token must match at
 *   least one of:
 *   - a stored **keyword** exactly,
 *   - a stored **keyword** partially (`shorter` of the two, length ≥ 3, is a
 *     substring of the other),
 *   - a **summary/location word** exactly, or equal to a `≥ 3` char prefix of
 *     it,
 *   - the memory's **person id** exactly.
 * - **Keyword filter** terms must appear verbatim among stored keyword terms
 *   (no substring matching).
 * - **Person id** is enforced at the repository call (`observeByPersonId`).
 * - **Dates** constrain the memory's day inclusively (`LocalDate`).
 *
 * ## Ranking (formula also documented in `docs/memory_search.md`)
 *
 * ```
 * score = base(matchReason) + 5*exactKeywords + 3*partialKeywords + summaryWords
 * ```
 * then results are sorted by `score` desc, `dateTime` desc, `memoryId` asc
 * (a strict, deterministic total order).
 */
@Singleton
class MemorySearchEngineImpl @Inject constructor(
    private val memoryRepository: MemoryRepository
) : MemorySearchEngine {

    override suspend fun search(query: MemorySearchQuery): List<MemorySearchResult> =
        withContext(Dispatchers.Default) {
            validate(query)

            val candidates = if (query.personId != null) {
                memoryRepository.observeByPersonId(query.personId).first()
            } else {
                memoryRepository.observeAll().first()
            }
            if (candidates.isEmpty()) {
                return@withContext emptyList()
            }

            val textTokens = tokenizeText(query.textQuery).distinct()
            val filterKeywords = query.keywords
                .map { normalize(it) }
                .filter { it.isNotEmpty() }
                .distinct()

            val ranked = candidates
                .mapNotNull { entity -> evaluate(entity, query, textTokens, filterKeywords) }
                .sortedWith(COMPARATOR)

            if (query.limit != null) ranked.take(query.limit) else ranked
        }

    private fun evaluate(
        entity: MemoryEntity,
        query: MemorySearchQuery,
        textTokens: List<String>,
        filterKeywords: List<String>
    ): MemorySearchResult? {
        val day = entity.dateTime.toLocalDate()
        if (query.startDate != null && day < query.startDate) return null
        if (query.endDate != null && day > query.endDate) return null

        val storedKeywords = entity.keywords.map { normalize(it) }.toSet()
        if (filterKeywords.isNotEmpty() && filterKeywords.any { it !in storedKeywords }) {
            return null
        }

        val exactTokenSet = textTokens.filter { it in storedKeywords }.toSet()
        val partialTokenSet = textTokens
            .filter { token -> token !in exactTokenSet && storedKeywords.any { partialMatch(token, it) } }
            .toSet()
        val summaryWords = (tokenizeText(entity.summary) + tokenizeText(entity.location.orEmpty())).toSet()
        val summaryTokenSet = textTokens
            .filter { token ->
                token !in exactTokenSet &&
                    token !in partialTokenSet &&
                    summaryWords.any { word -> wordMatch(word, token) }
            }
            .toSet()

        val personId = entity.personId
        val personIdMatched = personId != null && textTokens.any { token -> token == normalize(personId) }
        val textMatches = textTokens.all { token ->
            token in exactTokenSet ||
                token in partialTokenSet ||
                token in summaryTokenSet ||
                (personId != null && token == normalize(personId))
        }
        if (!textMatches) return null

        val exactStored = if (exactTokenSet.isEmpty()) emptyList() else entity.keywords.filter { keyword -> normalize(keyword) in exactTokenSet }
        val partialStored = entity.keywords.filter { keyword ->
            val normalized = normalize(keyword)
            normalized !in exactTokenSet && textTokens.any { token -> partialMatch(token, normalized) }
        }
        val filterStored = if (filterKeywords.isEmpty()) emptyList() else entity.keywords.filter { keyword -> normalize(keyword) in filterKeywords }

        val matchReason = when {
            exactStored.isNotEmpty() || filterStored.isNotEmpty() -> MemoryMatchReason.KEY_MATCH
            query.personId != null || personIdMatched -> MemoryMatchReason.PERSON_MATCH
            summaryTokenSet.isNotEmpty() -> MemoryMatchReason.SUMMARY_MATCH
            partialStored.isNotEmpty() -> MemoryMatchReason.PARTIAL_KEYWORD_MATCH
            query.startDate != null || query.endDate != null -> MemoryMatchReason.DATE_MATCH
            else -> MemoryMatchReason.UNRESTRICTED
        }

        val relevanceScore =
            baseScore(matchReason) +
                EXACT_KEYWORD_BONUS * (exactStored + filterStored).distinct().size +
                PARTIAL_KEYWORD_BONUS * partialStored.distinct().size +
                SUMMARY_WORD_BONUS * summaryTokenSet.size

        val matchedKeywords = listOf(exactStored, partialStored, filterStored)
            .flatten()
            .distinct()
            .sorted()

        return MemorySearchResult(
            memory = entity,
            matchReason = matchReason,
            relevanceScore = relevanceScore,
            matchedKeywords = matchedKeywords
        )
    }

    private fun validate(query: MemorySearchQuery) {
        val start = query.startDate
        val end = query.endDate
        if (start != null && end != null && start.isAfter(end)) {
            throw MemorySearchException.InvalidDateRange(start, end)
        }
        val limit = query.limit
        if (limit != null && limit < 1) {
            throw MemorySearchException.InvalidLimit(limit)
        }
    }

    /** `value` lower-cased (root locale), trimmed, collapses ASCII runs to a single space. */
    private fun normalize(value: String): String = value
        .lowercase(Locale.ROOT)
        .trim()
        .replace(WHITESPACE_REGEX, " ")

    /** Splits [value] into alphanumeric tokens, or an empty list for blank input. */
    private fun tokenizeText(value: String?): List<String> {
        if (value.isNullOrBlank()) return emptyList()
        return normalize(value).split(NON_WORD_REGEX).filter { it.isNotEmpty() }
    }

    /**
     * `true` when the summary word [word] is the token or starts with a
     * `≥-[MIN_MATCH_LENGTH]` char prefix of it (a typing-friendly near match,
     * avoiding trivial 1–2 char substring hits).
     */
    private fun wordMatch(word: String, token: String): Boolean {
        if (word == token) return true
        if (token.length < MIN_MATCH_LENGTH) return false
        return word.startsWith(token)
    }

    /**
     * `true` when the shorter of [token]/[keyword] (length ≥ [MIN_MATCH_LENGTH])
     * is a substring of the longer — the "partial keyword match" tier.
     */
    private fun partialMatch(token: String, keyword: String): Boolean {
        val shorter = if (token.length <= keyword.length) token else keyword
        val longer = if (token.length <= keyword.length) keyword else token
        if (shorter.length < MIN_MATCH_LENGTH) return false
        return longer.contains(shorter)
    }

    private fun baseScore(reason: MemoryMatchReason): Float = when (reason) {
        MemoryMatchReason.KEY_MATCH -> KEY_MATCH_WEIGHT
        MemoryMatchReason.PERSON_MATCH -> PERSON_MATCH_WEIGHT
        MemoryMatchReason.SUMMARY_MATCH -> SUMMARY_MATCH_WEIGHT
        MemoryMatchReason.PARTIAL_KEYWORD_MATCH -> PARTIAL_KEYWORD_MATCH_WEIGHT
        MemoryMatchReason.DATE_MATCH -> DATE_MATCH_WEIGHT
        MemoryMatchReason.UNRESTRICTED -> UNRESTRICTED_WEIGHT
    }

    companion object {
        /** Base weights per [MemoryMatchReason] (priority order). */
        const val KEY_MATCH_WEIGHT: Float = 100f
        const val PERSON_MATCH_WEIGHT: Float = 80f
        const val SUMMARY_MATCH_WEIGHT: Float = 60f
        const val PARTIAL_KEYWORD_MATCH_WEIGHT: Float = 40f
        const val DATE_MATCH_WEIGHT: Float = 20f
        const val UNRESTRICTED_WEIGHT: Float = 0f

        /** Score bonus per exactly matched stored keyword. */
        const val EXACT_KEYWORD_BONUS: Float = 5f

        /** Score bonus per partially matched stored keyword. */
        const val PARTIAL_KEYWORD_BONUS: Float = 3f

        /** Score bonus per distinct query token matched in summary/location text. */
        const val SUMMARY_WORD_BONUS: Float = 1f

        /** Minimum token length for prefix / substring near-matches. */
        const val MIN_MATCH_LENGTH: Int = 3

        private val WHITESPACE_REGEX = Regex("\\s+")
        private val NON_WORD_REGEX = Regex("[^a-z0-9]+")

        private val COMPARATOR: Comparator<MemorySearchResult> =
            compareByDescending<MemorySearchResult> { it.relevanceScore }
                .thenByDescending { it.memory.dateTime }
                .thenBy { it.memory.memoryId }
    }
}