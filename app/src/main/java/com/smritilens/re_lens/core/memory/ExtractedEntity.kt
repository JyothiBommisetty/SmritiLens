package com.smritilens.re_lens.core.memory

/**
 * Category of an extracted entity or keyword.
 *
 * @property PERSON a person's name, e.g. "Mary Smith"
 * @property PLACE a location, e.g. "garden", "hospital"
 * @property DATE a calendar date, e.g. "2025-03-04"
 * @property TIME a clock time, e.g. "19:00"
 * @property ACTION an activity, normalized to its base verb, e.g. "visit"
 * @property TOPIC a general content keyword
 * @property UNKNOWN a significant token the rules could not categorize
 */
enum class ExtractedEntityType {
    PERSON,
    PLACE,
    DATE,
    TIME,
    ACTION,
    TOPIC,
    UNKNOWN
}

/**
 * A recognized entity extracted from a [ConversationSummary].
 *
 * [value] is the display-normalized surface: names keep their casing
 * ("Mary Smith"), dates and times are canonical ("2025-03-04", "19:00"), and
 * everything else is lowercase. [mentions] is how many times the entity
 * appeared in the summary text.
 */
data class ExtractedEntity(
    val type: ExtractedEntityType,
    val value: String,
    val mentions: Int
)
