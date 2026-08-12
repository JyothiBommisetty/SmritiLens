package com.smritilens.re_lens.core.memory.reminder

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [DeterministicReminderEngine]: intent detection, explicit
 * absolute time/date resolution, relative-day rejection, malformed input and
 * determinism. No mocking framework, no coroutines, no Room.
 */
class DeterministicReminderEngineTest {

    private val engine = DeterministicReminderEngine()
    private val anchorDate = LocalDate.of(2026, 8, 11)

    private fun successOf(transcript: String): ReminderDraft {
        val result = engine.extractReminder(transcript, anchorDate)
        assertTrue(
            "Expected Success for: $transcript but was $result",
            result is ReminderExtractionResult.Success
        )
        return (result as ReminderExtractionResult.Success).draft
    }

    @Test
    fun remindWithMeridiemTime_anchorsBareTimeToConversationDate() {
        val draft = successOf("Please remind me to take the dog out at 6:30 pm.")

        assertEquals(LocalDateTime.of(2026, 8, 11, 18, 30), draft.scheduledTime)
        assertEquals("Please remind me to take the dog out", draft.title)
        assertEquals(null, draft.description)
    }

    @Test
    fun remindWithExplicitDate_overridesAnchorDate() {
        val draft = successOf("Remind me on 2026-08-14 at 9:00 am.")

        assertEquals(LocalDateTime.of(2026, 8, 14, 9, 0), draft.scheduledTime)
    }

    @Test
    fun remindWithClock24Time_isResolved() {
        val draft = successOf("Remind me to call the clinic at 14:45.")

        assertEquals(LocalDateTime.of(2026, 8, 11, 14, 45), draft.scheduledTime)
        assertEquals("Remind me to call the clinic", draft.title)
    }

    @Test
    fun meridiemWithoutMinutes_isResolvedToTopOfHour() {
        val draft = successOf("Remind me to buy milk at 9 pm.")

        assertEquals(LocalDateTime.of(2026, 8, 11, 21, 0), draft.scheduledTime)
    }

    @Test
    fun meridiemWithDottedForm_isSupported() {
        val draft = successOf("Remind me to take medicine at 3:15 p.m.")

        assertEquals(LocalDateTime.of(2026, 8, 11, 15, 15), draft.scheduledTime)
    }

    @Test
    fun medicationPhrasing_isAReminderIntent() {
        val draft = successOf("Take your medicine at 8:00 pm.")

        assertEquals(LocalDateTime.of(2026, 8, 11, 20, 0), draft.scheduledTime)
        assertEquals("Take your medicine", draft.title)
    }

    @Test
    fun donNotForget_isAReminderIntent() {
        val draft = successOf("Do not forget the umbrella, and remind me to buy milk at 7:00 am.")

        assertEquals(LocalDateTime.of(2026, 8, 11, 7, 0), draft.scheduledTime)
        assertTrue(draft.title.contains("remind me to buy milk"))
    }

    @Test
    fun transcriptWithoutReminderIntent_isNoReminder() {
        val result = engine.extractReminder(
            "We had lunch with Mary at the seaside garden.",
            anchorDate
        )

        assertEquals(ReminderExtractionResult.NoReminder, result)
    }

    @Test
    fun relativeDayTime_isNoReminder() {
        val result = engine.extractReminder("Remind me tomorrow at 9 am.", anchorDate)

        assertEquals(ReminderExtractionResult.NoReminder, result)
    }

    @Test
    fun nextWeekdayWithAbsoluteTime_isNoReminder() {
        val result = engine.extractReminder("Remind me next Monday at 3 pm.", anchorDate)

        assertEquals(ReminderExtractionResult.NoReminder, result)
    }

    @Test
    fun nextWeekWithAbsoluteTime_isNoReminder() {
        val result = engine.extractReminder("Remind me next week at 8 pm.", anchorDate)

        assertEquals(ReminderExtractionResult.NoReminder, result)
    }

    @Test
    fun durationRelativeWithAbsoluteTime_isNoReminder() {
        val result = engine.extractReminder("Remind me in two hours at 3 pm.", anchorDate)

        assertEquals(ReminderExtractionResult.NoReminder, result)
    }

    @Test
    fun weekdayNameWithAbsoluteTime_isNoReminder() {
        val result = engine.extractReminder("Remind me on Friday at 9 am.", anchorDate)

        assertEquals(ReminderExtractionResult.NoReminder, result)
    }

    @Test
    fun moreRelativeTimePhrases_withAbsoluteTime_areNoReminder() {
        val phrases = listOf(
            "Remind me next Tuesday at 9 am.",
            "Remind me next month at 8 am.",
            "Remind me last week at 8 am.",
            "Remind me last month at 8 am.",
            "Remind me this week at 8 am.",
            "Remind me this month at 8 am.",
            "Remind me this morning at 8 am.",
            "Remind me this afternoon at 8 am.",
            "Remind me this evening at 8 am.",
            "Remind me in 2 hours at 8 am.",
            "Remind me in one hour at 8 am.",
            "Remind me in 3 days at 8 am.",
            "Remind me in two weeks at 8 am.",
            "Remind me later at 8 am."
        )
        phrases.forEach { input ->
            assertEquals(
                "Expected NoReminder for: $input",
                ReminderExtractionResult.NoReminder,
                engine.extractReminder(input, anchorDate)
            )
        }
    }

    @Test
    fun relativePhraseInSeparateSentence_doesNotRejectReminderClause() {
        val draft = successOf(
            "We planned next Monday's trip. Remind me to take medicine at 8:00 pm."
        )

        assertEquals(LocalDateTime.of(2026, 8, 11, 20, 0), draft.scheduledTime)
    }

    @Test
    fun nonRelativeInPhrase_stillResolves() {
        val draft = successOf("Remind me to pay the bill at 3 pm in cash.")

        assertEquals(LocalDateTime.of(2026, 8, 11, 15, 0), draft.scheduledTime)
    }

    @Test
    fun reminderWithoutResolvableTime_isNoReminder() {
        val result = engine.extractReminder("Remind me to call the doctor.", anchorDate)

        assertEquals(ReminderExtractionResult.NoReminder, result)
    }

    @Test
    fun blankTranscript_isInvalidInputFailure() {
        val result = engine.extractReminder("   ", anchorDate)

        assertTrue(result is ReminderExtractionResult.Failure)
        val error = (result as ReminderExtractionResult.Failure).error
        assertTrue(error is ReminderExtractionException.InvalidTranscript)
    }

    @Test
    fun sameInput_alwaysYieldsSameResult() {
        val transcript = "Remind me to take medicine at 8:00 pm."
        val first = engine.extractReminder(transcript, anchorDate)
        val second = engine.extractReminder(transcript, anchorDate)

        assertEquals(first, second)
        assertEquals(
            (first as ReminderExtractionResult.Success).draft.scheduledTime,
            (second as ReminderExtractionResult.Success).draft.scheduledTime
        )
    }
}
