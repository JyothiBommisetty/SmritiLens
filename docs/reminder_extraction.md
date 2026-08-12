# Reminder Extraction (Task 5.11)

A deterministic, rule-based engine derives a reminder from a successfully
persisted conversation. The engine is pure CPU — regex + `java.time` — with no
model, no LLM, no clock and no persistence, so the same inputs always yield the
same result.

**Source:** `core/memory/reminder/` (production) + pure-JVM tests.

| File | Responsibility |
| ---- | -------------- |
| `ReminderEngine` | Interface: `extractReminder(transcript, anchorDate): ReminderExtractionResult`. |
| `DeterministicReminderEngine` | Default implementation (`@Singleton`, bound in `di/MemoryModule`). |
| `ReminderExtractionResult` | Sealed outcome: `Success(draft)` / `NoReminder` / `Failure(exception)`. |
| `ReminderExtractionException` | Typed failure (`InvalidTranscript` for blank input). |
| `ReminderDraft` | Immutable domain draft: `title`, `description?`, `scheduledTime: LocalDateTime`. |

`data/mapper/ReminderMapper.toEntity(draft, conversationId)` converts the draft
into the existing `ReminderEntity` at the data boundary.

## Where it runs

`ConversationArtifactProcessor` (the Task 5.8 durability worker) calls the
engine **after** the memory pipeline reports `"Memory saved"` and **before** the
staged artifact is deleted. The anchor date is `artifact.endTime` converted to a
UTC `LocalDate`. Reminder derivation is best-effort and **non-fatal**: it never
blocks or fails the memory persistence. Ordering, retry, replay and the crash
window are covered in `docs/conversation_artifact_durability.md`.

## Pipeline

1. **Blank input** → `Failure(InvalidTranscript)` (typed, never guessed).
2. **Normalize**: collapse all whitespace runs to a single space, trim.
3. **Detect intent**: the earliest occurrence of any intent marker (below).
   None → `NoReminder`.
4. **Isolate the clause**: the sentence (up to the next `.` / `!` / `?`)
   containing the intent marker. The dot scanner never splits on `a.m.` /
   `p.m.` dots and never treats a dot inside a decimal number as a terminator —
   a dot only ends the sentence when followed by whitespace or the end of the
   transcript.
5. **Reject unresolved relative time/date expressions**: if the clause contains
   any relative marker — `today` / `tonight` / `tomorrow` / `yesterday`,
   `next <weekday>` / `next week` / `next month` / `next year`, `last week` /
   `last month` / `last year`, `this morning` / `this afternoon` / `this
   evening` / `this week` / `this month` / `this year`, `in N minutes / hours /
   days / weeks / months / years`, `later`, or a bare weekday name — the clause
   is rejected as `NoReminder`, **even when an otherwise valid absolute clock
   time is also present**. v1 resolves explicit `yyyy-MM-dd` dates and explicit
   absolute clock times only; it never invents or silently resolves a relative
   date/time.
6. **Resolve time**: the *first* explicit absolute time in the clause —
   12 h with a meridiem or 24 h `HH:mm`. None → `NoReminder`.
7. **Resolve date**: the *first* explicit `yyyy-MM-dd` date in the clause, else
   the caller's `anchorDate`.
8. **Success**: `ReminderDraft(title, description = null, scheduledTime =
   LocalDateTime.of(date, time))`.

### Intent markers

| Pattern | Notes |
| ------- | ----- |
| `remind` / `reminder` | word-boundary, case-insensitive |
| `don't forget` / `do not forget` | apostrophe and curly-apostrophe forms |
| `take … {0,24} (medicine\|medication\|medicines\|medications\|meds\|pill\|pills\|tablet\|tablets)` | medication phrasing; up to 24 chars of intervening text, no `.`/`!`/`?` |

The **earliest** marker wins (deterministic on multiple intents).

### Time forms

- **12 h:** `H(:MM)?\s*(a.m.|p.m.|am|pm)` (dotted and plain meridiem forms).
  `12 am` → 00:00, `12 pm` → 12:00; omitted minutes → `:00`. The trailing
  `(?!\w)` guard prevents matching inside longer words.
- **24 h:** `(2[0-3]|[01]\d|\d):[0-5]\d` with a negative lookahead so a `3:15 pm`
  form is matched once, by the meridiem rule.

### Title derivation

The clause with the resolved time text and any explicit ISO date removed,
whitespace re-normalized, trailing punctuation trimmed, trailing connective
words removed (`at on in by to for the a an and then of`), first letter
capitalized, capped at 80 chars. `"Reminder"` is the fallback when nothing
remains. No description is derived in v1.

## Persistence and replay idempotency

The `reminders` table has **no `conversationId` column** and the schema is not
altered, so the draft maps onto the entity with the approved defaults:

- `RepeatRule.ONCE`, `ReminderStatus.ACTIVE`, `PatientResponse.NOT_ASKED`,
  `addedByCaregiver = false`, `medicineTag = null`.
- `reminderId` is a **name-based (deterministic) UUID** from
  `"$conversationId|$scheduledTime|${title.lowercase(ROOT)}"`. Because
  `reminderId` is the primary key, `ConversationArtifactProcessor` can
  `getById(...)` before `insert(...)`, so **replaying the same staged artifact
  (startup replay after a crash) cannot create a duplicate reminder** — an
  application-level at-least-once guard with no schema change.

## Explicitly out of scope (v1)

- Relative scheduling — `today`/`tomorrow`/`tonight`/`yesterday`, weekday
  names, `next`/`last`/`this` + week/month/year, `in N minutes/hours/days/
  weeks`, `later`, `this morning/afternoon/evening`. These are **rejected**
  (never resolved, never anchored): a clause mixing one with an absolute time
  also yields `NoReminder`. No relative date is ever invented or guessed.
- Recurrence (`RepeatRule` is pinned to `ONCE`).
- Notification / AlarmManager / WorkManager scheduling — the worker only
  persists; nothing fires reminders yet.
- Medication names / dosages (`medicineTag` stays `null`).
- Natural-language times ("lunch time", "evening") and dates written in words
  are not recognized as time/date forms at all.
- LLM-based extraction (a deterministic engine avoids fabricated reminders and
  is unit-testable without models).

## Testing

Pure JVM (JUnit 4, no mocking, no new dependencies):

- `core/memory/reminder/DeterministicReminderEngineTest` (12 tests) — intent
  detection, meridiem (dotted/plain), 24 h, omitted minutes, explicit-date
  override, relative-day rejection, non-reminder text, unresolvable time, blank
  input, determinism.
- `data/mapper/ReminderMapperTest` (4 tests) — entity defaults, deterministic
  UUID, distinct conversation/title yield distinct ids.
- `feature/conversation/durability/ConversationArtifactProcessorTest` (6
  additional tests) — the worker persists a reminder before completing the
  artifact, no-intent persists none, extraction failure still completes the
  artifact and reports via `onReminderError`, persistence failure does not
  break durability, cancellation propagates and keeps the staged copy, and
  replay of an already-reminded artifact inserts no duplicate.
