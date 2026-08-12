package com.smritilens.re_lens.core.memory.reminder

/**
 * Outcome of one [ReminderEngine.extractReminder] pass.
 *
 * The absence of a reminder is a first-class, non-error outcome: most
 * conversations contain no reminder intent at all. Genuinely unevaluable input
 * (a blank transcript) is a typed [Failure] so callers can distinguish "no
 * reminder here" from "could not evaluate".
 */
sealed interface ReminderExtractionResult {

    /** A deterministically resolvable reminder was extracted. */
    data class Success(val draft: ReminderDraft) : ReminderExtractionResult

    /** The transcript contains no reminder intent (or none that v1 can resolve). */
    data object NoReminder : ReminderExtractionResult

    /** The transcript could not be evaluated; [error] carries the typed cause. */
    data class Failure(val error: ReminderExtractionException) : ReminderExtractionResult
}
