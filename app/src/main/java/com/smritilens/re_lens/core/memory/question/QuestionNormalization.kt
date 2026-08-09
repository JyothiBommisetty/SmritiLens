package com.smritilens.re_lens.core.memory.question

import java.util.Locale

/**
 * Deterministic text normalization for repeated-question comparison.
 *
 * The pipeline is pure text transformation (no LLM, no cloud APIs):
 * 1. lowercase with [Locale.ROOT];
 * 2. expand a small list of obvious English contractions (e.g. `don't` → `do not`);
 * 3. strip punctuation and non-alphanumerics, treating them as separators;
 * 4. collapse runs of whitespace and trim;
 * 5. tokenize on whitespace;
 * 6. remove configured stop words.
 *
 * The result is order-preserving and duplicates collapsed, so any two phrasings
 * that carry the same meaningful words normalize to the same quotient.
 */
object QuestionNormalization {

    /** Default stop words chosen for short caregiver questions. */
    val DEFAULT_STOP_WORDS: Set<String> = setOf(
        "a", "an", "the", "and", "or", "of", "to", "in", "on", "at", "for",
        "is", "am", "are", "was", "were", "be", "been", "being", "do", "does",
        "did", "i", "you", "he", "she", "it", "we", "they", "this", "that",
        "these", "those", "there", "here", "what", "where", "when", "why",
        "how", "who", "whom", "my", "your", "our", "their", "his", "her",
        "its", "not", "no", "yes", "with", "from", "by", "about", "into",
        "out", "up", "down", "off", "over", "under", "then", "once", "so"
    )

    private val CONTRACTIONS: List<Pair<String, String>> = listOf(
        "cannot" to "can not",
        "won't" to "will not",
        "what's" to "what is",
        "where's" to "where is",
        "when's" to "when is",
        "why's" to "why is",
        "how's" to "how is",
        "who's" to "who is",
        "that's" to "that is",
        "there's" to "there is",
        "here's" to "here is",
        "it's" to "it is",
        "what're" to "what are",
        "where're" to "where are",
        "how're" to "how are",
        "who're" to "who are",
        "you're" to "you are",
        "they're" to "they are",
        "we're" to "we are",
        "i'm" to "i am",
        "don't" to "do not",
        "doesn't" to "does not",
        "didn't" to "did not",
        "isn't" to "is not",
        "aren't" to "are not",
        "wasn't" to "was not",
        "weren't" to "were not",
        "can't" to "cannot",
        "couldn't" to "could not",
        "shouldn't" to "should not",
        "wouldn't" to "would not",
        "hasn't" to "has not",
        "haven't" to "have not",
        "you've" to "you have",
        "we've" to "we have",
        "they've" to "they have",
        "i've" to "i have"
    )

    private val CONTRACTION_REGEXES: List<Pair<Regex, String>> =
        CONTRACTIONS.sortedByDescending { it.first.length }
            .map { (from, to) -> Regex("\\b$from\\b") to to }

    /**
     * Normalizes [query] into its meaningful tokens. Returns an empty set when
     * the input contains no meaningful words.
     */
    fun normalizeToTokens(
        query: String,
        stopWords: Set<String> = DEFAULT_STOP_WORDS
    ): Set<String> = normalizedWords(query, stopWords).toSet()

    /**
     * Normalizes [query] into its canonical string form (meaningful tokens in
     * original order, single-space separated, duplicates collapsed). Empty
     * when [query] contains no meaningful words.
     */
    fun normalizedQuery(
        query: String,
        stopWords: Set<String> = DEFAULT_STOP_WORDS
    ): String = normalizedWords(query, stopWords).joinToString(" ")

    private fun normalizedWords(
        query: String,
        stopWords: Set<String>
    ): List<String> {
        val lowered = query.lowercase(Locale.ROOT).trim()
        if (lowered.isEmpty()) return emptyList()

        var expanded = lowered
        for ((regex, replacement) in CONTRACTION_REGEXES) {
            expanded = regex.replace(expanded, replacement)
        }

        return expanded
            .replace(NON_ALPHANUMERIC, " ")
            .trim()
            .replace(WHITESPACE, " ")
            .split(" ")
            .distinct()
            .filter { it.isNotEmpty() && it !in stopWords }
    }

    private val NON_ALPHANUMERIC: Regex = Regex("[^a-z0-9]+")
    private val WHITESPACE: Regex = Regex("\\s+")
}