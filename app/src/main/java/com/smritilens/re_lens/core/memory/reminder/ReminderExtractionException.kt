package com.smritilens.re_lens.core.memory.reminder

/**
 * Typed failure raised by [ReminderEngine.extractReminder] for input that
 * cannot be evaluated.
 *
 * Expected validation failures are represented by sealed subtypes instead of a
 * generic exception, so callers can handle them without string matching.
 */
sealed class ReminderExtractionException(message: String) : Exception(message) {

    /** The transcript contains no meaningful text to evaluate. */
    class InvalidTranscript(message: String) : ReminderExtractionException(message)
}
