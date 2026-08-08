package com.smritilens.re_lens.core.memory

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Deterministic rule-based [KeywordExtractionEngine].
 *
 * Pipeline: normalize the summary text, then extract entities in a fixed order —
 * dates and times via regex, places via a phrase lexicon, actions via a
 * surface-form→base map, people via capitalized-word runs — and finally treat
 * every remaining significant token as a topic (or unknown when it carries
 * digits). All terms are normalized, deduplicated and sorted, so the output is
 * deterministic for the same input. No model and no LLM are involved.
 */
@Singleton
class RuleBasedKeywordExtractionEngine @Inject constructor() : KeywordExtractionEngine {

    /** Test seam: monotonic clock backing [KeywordExtractionResult.processingTimeMillis]. */
    internal var nowNanos: () -> Long = { System.nanoTime() }

    override fun extract(summary: ConversationSummary): KeywordExtractionResult {
        val started = nowNanos()
        val original = buildText(summary)
        if (original.isBlank()) {
            throw KeywordExtractionException(
                KeywordExtractionException.Reason.INVALID_INPUT,
                "Cannot extract keywords from an empty summary."
            )
        }
        val lower = original.lowercase()
        val tokens = TOKEN_REGEX.findAll(lower).map { it.value }.toList()
        val consumed = BooleanArray(tokens.size)
        val terms = LinkedHashMap<String, Term>()

        extractPlaces(tokens, terms, consumed)
        extractActions(tokens, terms, consumed)
        extractDates(lower, terms)
        extractTimes(lower, terms)
        extractPeople(original, terms, consumed)
        extractTopics(tokens, terms, consumed)

        val elapsed = ((nowNanos() - started) / 1_000_000L).coerceAtLeast(0L)
        val keywords = terms
            .map { (word, term) -> ExtractedKeyword(word, term.type, term.mentions) }
            .sortedWith(compareByDescending<ExtractedKeyword> { it.mentions }.thenBy { it.word })
        val grouped = { type: ExtractedEntityType ->
            terms.values
                .filter { it.type == type }
                .map { ExtractedEntity(it.type, it.display, it.mentions) }
                .sortedWith(compareByDescending<ExtractedEntity> { it.mentions }.thenBy { it.value })
        }
        return KeywordExtractionResult(
            keywords = keywords,
            people = grouped(ExtractedEntityType.PERSON),
            places = grouped(ExtractedEntityType.PLACE),
            dates = grouped(ExtractedEntityType.DATE),
            times = grouped(ExtractedEntityType.TIME),
            actions = grouped(ExtractedEntityType.ACTION),
            topics = grouped(ExtractedEntityType.TOPIC),
            processingTimeMillis = elapsed
        )
    }

    private fun buildText(summary: ConversationSummary): String = buildString {
        var first = true
        fun appendPart(text: String) {
            val trimmed = text.trim()
            if (trimmed.isNotEmpty()) {
                if (!first) append(". ")
                first = false
                append(trimmed)
            }
        }
        appendPart(summary.title)
        appendPart(summary.summary)
        summary.bulletPoints.forEach { appendPart(it) }
    }

    private fun addTerm(
        terms: MutableMap<String, Term>,
        key: String,
        type: ExtractedEntityType,
        display: String,
        count: Int = 1
    ) {
        val existing = terms[key]
        terms[key] = if (existing == null) {
            Term(type, count, display)
        } else {
            existing.copy(mentions = existing.mentions + count)
        }
    }

    private fun extractPlaces(
        tokens: List<String>,
        terms: MutableMap<String, Term>,
        consumed: BooleanArray
    ) {
        var i = 0
        while (i < tokens.size) {
            if (i + 1 < tokens.size) {
                val phrase = tokens[i] + " " + tokens[i + 1]
                if (PLACES.contains(phrase)) {
                    addTerm(terms, phrase, ExtractedEntityType.PLACE, phrase)
                    consumed[i] = true
                    consumed[i + 1] = true
                    i += 2
                    continue
                }
            }
            val single = tokens[i]
            if (PLACES.contains(single)) {
                addTerm(terms, single, ExtractedEntityType.PLACE, single)
                consumed[i] = true
            }
            i++
        }
    }

    private fun extractActions(
        tokens: List<String>,
        terms: MutableMap<String, Term>,
        consumed: BooleanArray
    ) {
        for (i in tokens.indices) {
            if (consumed[i]) continue
            val base = ACTION_BASES[tokens[i]] ?: continue
            addTerm(terms, base, ExtractedEntityType.ACTION, base)
        }
    }

    private fun extractDates(lower: String, terms: MutableMap<String, Term>) {
        ISO_DATE.findAll(lower).forEach { m ->
            val year = m.groupValues[1]
            val month = pad2(m.groupValues[2].toIntOrNull() ?: return@forEach)
            val day = pad2(m.groupValues[3].toIntOrNull() ?: return@forEach)
            val value = "$year-$month-$day"
            addTerm(terms, value, ExtractedEntityType.DATE, value)
        }
        SLASH_DATE.findAll(lower).forEach { m ->
            val month = pad2(m.groupValues[1].toIntOrNull() ?: return@forEach)
            val day = pad2(m.groupValues[2].toIntOrNull() ?: return@forEach)
            val year = normalizeYear(m.groupValues[3])
            val value = "$year-$month-$day"
            addTerm(terms, value, ExtractedEntityType.DATE, value)
        }
        MONTH_FIRST.findAll(lower).forEach { m ->
            val month = MONTH_NUMBERS[m.groupValues[1]] ?: return@forEach
            val day = m.groupValues[2].toIntOrNull() ?: return@forEach
            val value = buildDate(month, day, m.groupValues[3])
            addTerm(terms, value, ExtractedEntityType.DATE, value)
        }
        DAY_FIRST.findAll(lower).forEach { m ->
            val day = m.groupValues[1].toIntOrNull() ?: return@forEach
            val month = MONTH_NUMBERS[m.groupValues[2]] ?: return@forEach
            val value = buildDate(month, day, m.groupValues[3])
            addTerm(terms, value, ExtractedEntityType.DATE, value)
        }
        WEEKDAY.findAll(lower).forEach { m ->
            val value = m.groupValues[1]
            addTerm(terms, value, ExtractedEntityType.DATE, value)
        }
    }

    private fun extractTimes(lower: String, terms: MutableMap<String, Term>) {
        CLOCK_TIME.findAll(lower).forEach { m ->
            val hour = m.groupValues[1].toIntOrNull() ?: return@forEach
            val minute = m.groupValues[2].toIntOrNull() ?: return@forEach
            val value = normalizeClock(hour, minute, m.groupValues[4].lowercase()) ?: return@forEach
            addTerm(terms, value, ExtractedEntityType.TIME, value)
        }
        HOUR_MERIDIEM.findAll(lower).forEach { m ->
            val hour = m.groupValues[1].toIntOrNull() ?: return@forEach
            val value = normalizeClock(hour, 0, m.groupValues[2].lowercase()) ?: return@forEach
            addTerm(terms, value, ExtractedEntityType.TIME, value)
        }
    }

    private fun extractPeople(
        original: String,
        terms: MutableMap<String, Term>,
        consumed: BooleanArray
    ) {
        val runs = mutableListOf<NameRun>()
        var current = mutableListOf<String>()
        var currentIndices = mutableListOf<Int>()
        var currentSentenceInitial = false
        var sentenceInitial = true
        var prevEnd = 0
        var index = 0
        for (m in TOKEN_REGEX.findAll(original)) {
            val separator = original.substring(prevEnd, m.range.first)
            if (separator.isNotEmpty()) {
                sentenceInitial = separator.any { it == '.' || it == '!' || it == '?' }
            }
            val raw = m.value.removeSuffix("'s").removeSuffix("’s")
            if (raw.firstOrNull()?.isUpperCase() == true && !isExcludedNameWord(raw.lowercase())) {
                if (current.isEmpty()) currentSentenceInitial = sentenceInitial
                current.add(raw)
                currentIndices.add(index)
            } else {
                flushRun(current, currentIndices, currentSentenceInitial, runs)
            }
            prevEnd = m.range.last + 1
            index++
        }
        flushRun(current, currentIndices, currentSentenceInitial, runs)
        for (run in runs) {
            val key = run.words.joinToString(" ") { it.lowercase() }
            val display = run.words.joinToString(" ") { normalizeName(it) }
            addTerm(terms, key, ExtractedEntityType.PERSON, display)
            run.indices.forEach { consumed[it] = true }
        }
    }

    private fun flushRun(
        current: MutableList<String>,
        indices: MutableList<Int>,
        sentenceInitial: Boolean,
        out: MutableList<NameRun>
    ) {
        if (current.isNotEmpty()) {
            if (current.size >= 2 || !sentenceInitial) {
                out.add(NameRun(current.toList(), indices.toList()))
            }
        }
        current.clear()
        indices.clear()
    }

    private fun extractTopics(
        tokens: List<String>,
        terms: MutableMap<String, Term>,
        consumed: BooleanArray
    ) {
        for (i in tokens.indices) {
            if (consumed[i]) continue
            val token = tokens[i]
            if (token.length < 3 || STOP_WORDS.contains(token)) continue
            if (token.all { it.isDigit() }) continue
            if (MONTH_WORDS.contains(token) || DAY_WORDS.contains(token)) continue
            if (terms.containsKey(token)) continue
            val type = if (token.any { it.isDigit() }) {
                ExtractedEntityType.UNKNOWN
            } else {
                ExtractedEntityType.TOPIC
            }
            addTerm(terms, token, type, token)
        }
    }

    private fun isExcludedNameWord(word: String): Boolean =
        word.length == 1 ||
            STOP_WORDS.contains(word) ||
            PLACES.contains(word) ||
            ACTION_BASES.containsKey(word) ||
            MONTH_WORDS.contains(word) ||
            DAY_WORDS.contains(word)

    private fun normalizeName(raw: String): String =
        if (raw.length > 1 && raw == raw.uppercase()) {
            raw.lowercase().replaceFirstChar { it.uppercase() }
        } else {
            raw
        }

    private fun buildDate(month: Int, day: Int, year: String): String =
        if (year.isNotEmpty()) {
            "${normalizeYear(year)}-${pad2(month)}-${pad2(day)}"
        } else {
            "${pad2(month)}-${pad2(day)}"
        }

    private fun normalizeYear(year: String): String = if (year.length == 2) "20$year" else year

    private fun normalizeClock(hour: Int, minute: Int, meridiem: String): String? {
        if (minute !in 0..59) return null
        var h = hour
        if (meridiem.isNotEmpty()) {
            if (h !in 1..12) return null
            val isPm = meridiem.startsWith("p")
            if (isPm && h < 12) h += 12
            if (!isPm && h == 12) h = 0
        } else {
            if (h !in 0..23) return null
        }
        return "${pad2(h)}:${pad2(minute)}"
    }

    private fun pad2(value: Int): String = value.toString().padStart(2, '0')

    private data class Term(
        val type: ExtractedEntityType,
        val mentions: Int,
        val display: String
    )

    private data class NameRun(
        val words: List<String>,
        val indices: List<Int>
    )

    private companion object {
        private val TOKEN_REGEX = Regex("[\\p{L}\\p{N}]+(?:['’\\-][\\p{L}\\p{N}]+)*")

        private val STOP_WORDS: Set<String> = setOf(
            "the", "a", "an", "and", "or", "but", "if", "then", "else", "for", "of",
            "in", "on", "at", "to", "from", "with", "by", "is", "are", "was", "were",
            "be", "been", "being", "do", "does", "did", "have", "has", "had", "having",
            "i", "you", "he", "she", "it", "we", "they", "me", "him", "her", "us",
            "them", "my", "your", "his", "its", "our", "their", "this", "that", "these",
            "those", "there", "here", "when", "where", "why", "how", "what", "who",
            "whom", "which", "whose", "not", "no", "so", "just", "very", "too", "can",
            "could", "would", "should", "will", "shall", "may", "might", "must", "about",
            "into", "over", "under", "again", "further", "once", "than", "as", "because",
            "while", "during", "before", "after", "up", "down", "out", "off", "also",
            "even", "still", "much", "many", "more", "most", "some", "any", "all",
            "each", "every", "both", "few", "such", "only", "own", "same", "yes",
            "well", "oh", "okay", "now", "soon", "back", "ago", "today", "tomorrow",
            "yesterday", "last", "next", "later", "earlier", "really", "quite",
            "actually", "maybe", "perhaps", "around", "nearly", "almost", "anyway"
        )

        private val PLACES: Set<String> = setOf(
            "garden", "park", "hospital", "home", "house", "kitchen", "living room",
            "bedroom", "bathroom", "balcony", "office", "store", "market", "supermarket",
            "shop", "temple", "church", "mosque", "beach", "lake", "river", "cinema",
            "theatre", "theater", "restaurant", "cafe", "café", "station", "airport",
            "village", "town", "city", "street", "road", "lane", "school", "library",
            "museum", "mall", "backyard", "farm", "meadow", "woods", "forest", "mountain",
            "sea", "bus stop", "parking lot", "nursing home", "care home", "churchyard",
            "zoo", "playground", "porch", "terrace", "lobby", "waiting room", "gym",
            "pool", "dining room", "basement", "garage", "courtyard", "pharmacy",
            "bakery", "post office", "garden center"
        )

        private val ACTION_BASES: Map<String, String> = mapOf(
            "go" to "go", "went" to "go", "going" to "go", "goes" to "go",
            "visit" to "visit", "visited" to "visit", "visiting" to "visit", "visits" to "visit",
            "meet" to "meet", "met" to "meet", "meeting" to "meet", "meets" to "meet",
            "eat" to "eat", "ate" to "eat", "eating" to "eat", "eats" to "eat",
            "cook" to "cook", "cooked" to "cook", "cooking" to "cook", "cooks" to "cook",
            "walk" to "walk", "walked" to "walk", "walking" to "walk", "walks" to "walk",
            "talk" to "talk", "talked" to "talk", "talking" to "talk", "talks" to "talk",
            "call" to "call", "called" to "call", "calling" to "call", "calls" to "call",
            "watch" to "watch", "watched" to "watch", "watching" to "watch", "watches" to "watch",
            "play" to "play", "played" to "play", "playing" to "play", "plays" to "play",
            "help" to "help", "helped" to "help", "helping" to "help", "helps" to "help",
            "read" to "read", "reading" to "read", "reads" to "read",
            "sing" to "sing", "sang" to "sing", "sung" to "sing", "singing" to "sing", "sings" to "sing",
            "dance" to "dance", "danced" to "dance", "dancing" to "dance", "dances" to "dance",
            "paint" to "paint", "painted" to "paint", "painting" to "paint", "paints" to "paint",
            "listen" to "listen", "listened" to "listen", "listening" to "listen", "listens" to "listen",
            "remember" to "remember", "remembered" to "remember", "remembering" to "remember", "remembers" to "remember",
            "tell" to "tell", "told" to "tell", "telling" to "tell", "tells" to "tell",
            "hug" to "hug", "hugged" to "hug", "hugging" to "hug", "hugs" to "hug",
            "bake" to "bake", "baked" to "bake", "baking" to "bake", "bakes" to "bake",
            "buy" to "buy", "bought" to "buy", "buying" to "buy", "buys" to "buy",
            "sit" to "sit", "sat" to "sit", "sitting" to "sit", "sits" to "sit",
            "laugh" to "laugh", "laughed" to "laugh", "laughing" to "laugh", "laughs" to "laugh",
            "work" to "work", "worked" to "work", "working" to "work", "works" to "work",
            "rest" to "rest", "rested" to "rest", "resting" to "rest", "rests" to "rest",
            "sleep" to "sleep", "slept" to "sleep", "sleeping" to "sleep", "sleeps" to "sleep",
            "shop" to "shop", "shopped" to "shop", "shopping" to "shop", "shops" to "shop",
            "drive" to "drive", "drove" to "drive", "driving" to "drive", "drives" to "drive",
            "water" to "water", "watered" to "water", "watering" to "water", "waters" to "water",
            "plant" to "plant", "planted" to "plant", "planting" to "plant", "plants" to "plant",
            "clean" to "clean", "cleaned" to "clean", "cleaning" to "clean", "cleans" to "clean",
            "celebrate" to "celebrate", "celebrated" to "celebrate", "celebrating" to "celebrate", "celebrates" to "celebrate",
            "pray" to "pray", "prayed" to "pray", "praying" to "pray", "prays" to "pray",
            "wait" to "wait", "waited" to "wait", "waiting" to "wait", "waits" to "wait",
            "thank" to "thank", "thanked" to "thank", "thanking" to "thank", "thanks" to "thank",
            "start" to "start", "started" to "start", "starting" to "start", "starts" to "start",
            "stop" to "stop", "stopped" to "stop", "stopping" to "stop", "stops" to "stop",
            "want" to "want", "wanted" to "want", "wanting" to "want", "wants" to "want",
            "look" to "look", "looked" to "look", "looking" to "look", "looks" to "look",
            "smile" to "smile", "smiled" to "smile", "smiling" to "smile", "smiles" to "smile",
            "come" to "come", "came" to "come", "coming" to "come", "comes" to "come",
            "make" to "make", "made" to "make", "making" to "make", "makes" to "make",
            "take" to "take", "took" to "take", "taking" to "take", "takes" to "take",
            "write" to "write", "wrote" to "write", "writing" to "write", "writes" to "write",
            "leave" to "leave", "left" to "leave", "leaving" to "leave", "leaves" to "leave",
            "return" to "return", "returned" to "return", "returning" to "return", "returns" to "return",
            "enjoy" to "enjoy", "enjoyed" to "enjoy", "enjoying" to "enjoy", "enjoys" to "enjoy",
            "share" to "share", "shared" to "share", "sharing" to "share", "shares" to "share",
            "feel" to "feel", "felt" to "feel", "feeling" to "feel", "feels" to "feel",
            "hope" to "hope", "hoped" to "hope", "hoping" to "hope", "hopes" to "hope",
            "try" to "try", "tried" to "try", "trying" to "try", "tries" to "try",
            "ask" to "ask", "asked" to "ask", "asking" to "ask", "asks" to "ask",
            "answer" to "answer", "answered" to "answer", "answering" to "answer", "answers" to "answer",
            "wave" to "wave", "waved" to "wave", "waving" to "wave", "waves" to "wave",
            "kiss" to "kiss", "kissed" to "kiss", "kissing" to "kiss", "kisses" to "kiss",
            "say" to "say", "said" to "say", "saying" to "say", "says" to "say"
        )

        private val MONTHS: List<Pair<String, Int>> = listOf(
            "january" to 1, "jan" to 1,
            "february" to 2, "feb" to 2,
            "march" to 3, "mar" to 3,
            "april" to 4, "apr" to 4,
            "may" to 5,
            "june" to 6, "jun" to 6,
            "july" to 7, "jul" to 7,
            "august" to 8, "aug" to 8,
            "september" to 9, "sept" to 9, "sep" to 9,
            "october" to 10, "oct" to 10,
            "november" to 11, "nov" to 11,
            "december" to 12, "dec" to 12
        )

        private val MONTH_WORDS: Set<String> = MONTHS.map { it.first }.toSet()
        private val MONTH_NUMBERS: Map<String, Int> = MONTHS.toMap()
        private val MONTH_ALTERNATION: String =
            MONTH_WORDS.sortedByDescending { it.length }.joinToString("|")

        private val DAY_WORDS: Set<String> = setOf(
            "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday"
        )

        private val ISO_DATE = Regex("""\b(\d{4})-(\d{1,2})-(\d{1,2})\b""")
        private val SLASH_DATE = Regex("""\b(\d{1,2})/(\d{1,2})/(\d{2,4})\b""")
        private val MONTH_FIRST = Regex(
            """\b($MONTH_ALTERNATION)\s+(\d{1,2})(?:st|nd|rd|th)?(?:,\s*(\d{2,4}))?\b"""
        )
        private val DAY_FIRST = Regex(
            """\b(\d{1,2})(?:st|nd|rd|th)?\s+($MONTH_ALTERNATION)(?:,?\s*(\d{2,4}))?\b"""
        )
        private val WEEKDAY = Regex(
            """\b(monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b"""
        )
        private val CLOCK_TIME = Regex(
            """\b(\d{1,2}):(\d{2})(?::(\d{2}))?\s*(am|pm|a\.m\.|p\.m\.)?\b"""
        )
        private val HOUR_MERIDIEM = Regex("""\b(\d{1,2})\s?(am|pm)\b""")
    }
}
