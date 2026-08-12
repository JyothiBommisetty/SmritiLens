package com.smritilens.re_lens.core.memory.reminder

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Deterministic rule-based [ReminderEngine].
 *
 * Pipeline: reject blank input as a typed failure, normalize whitespace, detect
 * the earliest reminder-intent marker, isolate the sentence that contains it,
 * reject unresolved relative time/date expressions (never resolvable in v1,
 * even when an absolute clock time is also present), then resolve the first
 * explicit absolute time in that sentence (24h `HH:MM` or 12h `H(:MM)? am/pm`),
 * optionally anchored to an explicit `yyyy-MM-dd` date, else to [anchorDate].
 * The title is the intent sentence with the resolved time (and any explicit
 * date) removed, normalized and capped.
 *
 * The engine is pure CPU — regex + `java.time` — with no model, no LLM, no
 * clock and no persistence, so the same inputs always yield the same result.
 * No reminder intent, or an intent whose time cannot be resolved
 * deterministically, yields [ReminderExtractionResult.NoReminder] rather than a
 * fabricated reminder.
 */
@Singleton
class DeterministicReminderEngine @Inject constructor() : ReminderEngine {

    override fun extractReminder(
        transcript: String,
        anchorDate: LocalDate
    ): ReminderExtractionResult {
        if (transcript.isBlank()) {
            return ReminderExtractionResult.Failure(
                ReminderExtractionException.InvalidTranscript(
                    "Cannot extract a reminder from a blank transcript."
                )
            )
        }
        val normalized = WHITESPACE_REGEX.replace(transcript, " ").trim()
        val intentIndex = detectIntent(normalized) ?: return ReminderExtractionResult.NoReminder
        val clause = sentenceContaining(normalized, intentIndex)
        if (RELATIVE_TIME_REGEX.containsMatchIn(clause.lowercase())) {
            return ReminderExtractionResult.NoReminder
        }
        val time = resolveTime(clause) ?: return ReminderExtractionResult.NoReminder
        val date = resolveDate(clause) ?: anchorDate
        return ReminderExtractionResult.Success(
            ReminderDraft(
                title = deriveTitle(clause, time),
                description = null,
                scheduledTime = LocalDateTime.of(date, time.value)
            )
        )
    }

    /** Start index of the earliest intent marker, or `null` when none matches. */
    private fun detectIntent(normalized: String): Int? =
        INTENT_PATTERNS.asSequence()
            .flatMap { pattern -> pattern.findAll(normalized) }
            .minByOrNull { it.range.first }
            ?.range
            ?.first

    /** The sentence (up to and including the next `.`, `!` or `?`) containing [index]. */
    private fun sentenceContaining(text: String, index: Int): String {
        val sentenceStart =
            maxOf(text.lastIndexOfAny(SENTENCE_ENDINGS, (index - 1).coerceAtLeast(0)) + 1, 0)
        val sentenceEnd = firstSentenceEnd(text, index)?.plus(1) ?: text.length
        return text.substring(sentenceStart, sentenceEnd)
    }

    /**
     * Index of the first real sentence terminator at or after [fromIndex], or
     * `null`. Dots inside `a.m.`/`p.m.` and decimal numbers are **not** sentence
     * terminators; a dot only ends the sentence when followed by whitespace or
     * the end of the transcript.
     */
    private fun firstSentenceEnd(text: String, fromIndex: Int): Int? {
        var i = fromIndex
        while (i < text.length) {
            when (text[i]) {
                '!', '?' -> return i
                '.' -> {
                    val next = if (i + 1 < text.length) text[i + 1] else null
                    val prev = if (i - 1 >= 0) text[i - 1] else null
                    val prevPrev = if (i - 2 >= 0) text[i - 2] else null
                    val insideAbbreviation =
                        (next == 'm' && i + 2 < text.length && text[i + 2] == '.') ||
                            (prev == 'm' && prevPrev == '.')
                    val followedByBoundary =
                        next == null || next == ' ' || next == '\n' || next == '\t' || next == '\r'
                    if (!insideAbbreviation && followedByBoundary) return i
                }
            }
            i++
        }
        return null
    }

    /** First explicit absolute time in [clause], or `null` when none resolves. */
    private fun resolveTime(clause: String): TimeMatch? {
        val candidates = mutableListOf<TimeMatch>()
        MERIDIEM_TIME.findAll(clause).forEach { match ->
            val hour = match.groupValues[1].toInt()
            val minute = match.groups[2]?.value?.toIntOrNull() ?: 0
            val isPm = match.groupValues[3].lowercase().startsWith("p")
            val hour24 = if (isPm) {
                if (hour == 12) 12 else hour + 12
            } else {
                if (hour == 12) 0 else hour
            }
            candidates += TimeMatch(
                value = LocalTime.of(hour24, minute),
                text = match.value.trim(),
                startIndex = match.range.first
            )
        }
        CLOCK_24.findAll(clause).forEach { match ->
            candidates += TimeMatch(
                value = LocalTime.of(match.groupValues[1].toInt(), match.groupValues[2].toInt()),
                text = match.value.trim(),
                startIndex = match.range.first
            )
        }
        return candidates.minByOrNull { it.startIndex }
    }

    /** First explicit valid `yyyy-MM-dd` date in [clause], or `null`. */
    private fun resolveDate(clause: String): LocalDate? =
        ISO_DATE.findAll(clause).firstNotNullOfOrNull { match ->
            runCatching { LocalDate.parse(match.value) }.getOrNull()
        }

    /** Title = the intent clause with the resolved time and any explicit date removed. */
    private fun deriveTitle(clause: String, time: TimeMatch): String {
        var cleaned = clause.replace(time.text, " ")
        ISO_DATE.findAll(clause).forEach { match -> cleaned = cleaned.replace(match.value, " ") }
        cleaned = WHITESPACE_REGEX.replace(cleaned, " ")
            .trimEnd('.', '!', '?', ',', ';', ':')
            .trim()
            .let { removeTrailingNoise(it) }
        if (cleaned.isBlank()) return FALLBACK_TITLE
        return cleaned.replaceFirstChar { it.uppercaseChar() }.take(TITLE_MAX_LENGTH)
    }

    /** Removes trailing connective words left behind after the time is stripped. */
    private fun removeTrailingNoise(text: String): String {
        var result = text
        while (true) {
            val parts = result.split(WHITESPACE_REGEX)
            val last = parts.lastOrNull() ?: return ""
            if (last.lowercase() in TRAILING_NOISE_WORDS && parts.size > 1) {
                result = parts.dropLast(1).joinToString(" ")
            } else {
                return result
            }
        }
    }

    private data class TimeMatch(
        val value: LocalTime,
        val text: String,
        val startIndex: Int
    )

    private companion object {
        val WHITESPACE_REGEX = Regex("\\s+")
        val SENTENCE_ENDINGS = charArrayOf('.', '!', '?')

        val INTENT_PATTERNS: List<Regex> = listOf(
            Regex("\\bremind\\b", RegexOption.IGNORE_CASE),
            Regex("\\breminder\\b", RegexOption.IGNORE_CASE),
            Regex("\\bdon['\u2019]?t\\s+forget\\b", RegexOption.IGNORE_CASE),
            Regex("\\bdo\\s+not\\s+forget\\b", RegexOption.IGNORE_CASE),
            Regex(
                "\\btake\\b[^.!?]{0,24}\\b" +
                    "(?:medicine|medication|medicines|medications|meds|pill|pills|tablet|tablets)\\b",
                RegexOption.IGNORE_CASE
            )
        )

        val MERIDIEM_TIME = Regex(
            "\\b(1[0-2]|0?[1-9])(?::([0-5]\\d))?\\s*(a\\.m\\.|p\\.m\\.|am|pm)(?!\\w)",
            RegexOption.IGNORE_CASE
        )

        val CLOCK_24 = Regex(
            "\\b(2[0-3]|[01]\\d|\\d):([0-5]\\d)\\b" +
                "(?!\\s*(?:a\\.m\\.|p\\.m\\.|am|pm))",
            RegexOption.IGNORE_CASE
        )

        val ISO_DATE = Regex("\\b(\\d{4})-(\\d{2})-(\\d{2})\\b")

        /**
         * Unresolved relative time/date markers. v1 resolves explicit absolute
         * clock times and explicit `yyyy-MM-dd` dates only — any relative marker
         * makes the clause unevaluable, so the whole clause is rejected as
         * [ReminderExtractionResult.NoReminder] even when an otherwise valid
         * absolute time is also present (no invented/silently-anchored dates).
         */
        val RELATIVE_TIME_REGEX = Regex(
            "\\b(?:today|tonight|tomorrow|yesterday)\\b|" +
                "\\bnext\\s+(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday|week|month|year)\\b|" +
                "\\blast\\s+(?:week|month|year)\\b|" +
                "\\bthis\\s+(?:morning|afternoon|evening|week|month|year)\\b|" +
                "\\b(?:monday|tuesday|wednesday|thursday|friday|saturday|sunday)\\b|" +
                "\\bin\\s+(?:a\\s+)?(?:\\d+|[a-z]+)\\s+(?:minutes?|hours?|days?|weeks?|months?|years?)\\b|" +
                "\\blater\\b",
            RegexOption.IGNORE_CASE
        )

        val TRAILING_NOISE_WORDS = setOf(
            "at", "on", "in", "by", "to", "for", "the", "a", "an", "and", "then", "of"
        )

        const val TITLE_MAX_LENGTH = 80
        const val FALLBACK_TITLE = "Reminder"
    }
}
