package com.smritilens.re_lens.core.memory.reminder

import java.time.LocalDate

/**
 * Extracts a deterministic reminder draft from a conversation transcript.
 *
 * The real, domain-driven reminder engine that shadows the legacy
 * contract-only `core/ai/contracts/ReminderEngine` — the same pattern the real
 * `core/memory/SummarizationEngine` and `core/memory/search/MemorySearchEngine`
 * use to shadow their legacy `core/ai/contracts` shells.
 *
 * Determinism: the same [transcript] and [anchorDate] always yield the same
 * result. No model, no LLM, no clock and no persistence are involved; callers
 * should invoke it off the main thread (the durability worker already runs on
 * `Dispatchers.Default`).
 *
 * v1 scope (see `docs/reminder_extraction.md`): reminder intents (`remind`,
 * `reminder`, `don't forget`, `do not forget`, and the medication phrasing
 * `take … medicine/medication/pill(s)/tablet(s)`); explicit absolute times
 * only (24h `HH:MM` or 12h `H(:MM)? am/pm`), optionally with an explicit
 * `yyyy-MM-dd` date. Relative dates (`today`, `tomorrow`, `tonight`,
 * `yesterday`) are not resolved and produce [ReminderExtractionResult.NoReminder].
 */
interface ReminderEngine {

    /**
     * Extracts one reminder from [transcript], anchoring a bare time to
     * [anchorDate] (the conversation's end-time UTC date, supplied by the
     * caller — never the wall clock).
     *
     * @return [ReminderExtractionResult.Success] with the extracted draft,
     *   [ReminderExtractionResult.NoReminder] when the transcript contains no
     *   resolvable reminder, or [ReminderExtractionResult.Failure] with a typed
     *   [ReminderExtractionException] when the input cannot be evaluated
     */
    fun extractReminder(
        transcript: String,
        anchorDate: LocalDate
    ): ReminderExtractionResult
}
