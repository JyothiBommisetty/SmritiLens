# Keyword Extraction Engine (Task 4.2)

> Milestone 4 — Task 4.2 (Keyword Extraction Engine)
>
> This task builds a deterministic, rule-based keyword extraction engine in
> `core/memory/`. It accepts the Task 4.1 `ConversationSummary` and returns an
> immutable `KeywordExtractionResult`. It uses **no model and no LLM**. It does
> **not** implement memory creation, repositories, Room, search, repeated
> question detection, or persistence.

## Scope

| In scope (this task)                                   | Explicitly out of scope      |
| ------------------------------------------------------ | ---------------------------- |
| `core/memory/` keyword extraction                       | Memory creation              |
| `KeywordExtractionEngine` (accepts `ConversationSummary`) | Repositories / Room          |
| `RuleBasedKeywordExtractionEngine` (regex + lexicons)   | Search / repeated questions  |
| `KeywordExtractionResult` (immutable)                   | Persistence                  |
| `ExtractedEntity` / `ExtractedKeyword` / `ExtractedEntityType` | Any LLM involvement    |
| `KeywordExtractionException` (typed)                    | —                            |

## Architecture

```
ConversationSummary  (Task 4.1 — the ONLY input)
        │  title + summary + bulletPoints
        ▼
KeywordExtractionEngine  (interface)
        │  RuleBasedKeywordExtractionEngine
        │     │  1. normalize text
        │     │  2. DATE   — regex (ISO / slash / month-name / weekday)
        │     │  3. TIME   — regex (HH:MM, am/pm → 24h)
        │     │  4. PLACE  — phrase lexicon
        │     │  5. ACTION — surface-form → base verb map
        │     │  6. PERSON — capitalized-word runs
        │     │  7. TOPIC / UNKNOWN — remaining significant tokens
        │     ▼
        │  normalize → deduplicate → sort (deterministic)
        ▼
KeywordExtractionResult  (keywords + people/places/dates/times/actions/topics
                          + processingTimeMillis)
```

| Component | Responsibility |
| --------- | -------------- |
| `KeywordExtractionEngine` | Contract: `fun extract(summary: ConversationSummary): KeywordExtractionResult`. Pure CPU, no IO, no model. |
| `RuleBasedKeywordExtractionEngine` | `@Singleton` deterministic extractor. Regex for dates/times, phrase lexicon for places, surface→base map for actions, capitalized-run heuristic for people, stop-word filtered tokens for topics/unknowns. |
| `KeywordExtractionResult` | Immutable outcome: `keywords` (flat index) + typed `people`/`places`/`dates`/`times`/`actions`/`topics` lists + `processingTimeMillis`. |
| `ExtractedEntity` | Recognized entity: `type`, display-normalized `value`, `mentions`. |
| `ExtractedKeyword` | Index entry: lowercase `word`, `type`, `mentions`. |
| `ExtractedEntityType` | `PERSON`, `PLACE`, `DATE`, `TIME`, `ACTION`, `TOPIC`, `UNKNOWN`. |
| `KeywordExtractionException` | Typed failure: `INVALID_INPUT` when the summary has no text at all. |

## Extraction pipeline

1. **Normalize** — title, summary and bullet points are trimmed and joined with
   `. ` separators so every unit starts a sentence (which anchors the person
   heuristic).
2. **Tokenize** — `[\p{L}\p{N}]+(?:['’\-][\p{L}\p{N}]+)*` over a lowercased copy;
   a `consumed` mask tracks tokens already claimed by a phrase/name.
3. **Dates** — regex over the lowercased text:
   - `2025-03-04` (ISO) → `2025-03-04`
   - `05/06/2023` (slash) → `2023-05-06` (2-digit years get a `20` prefix)
   - `March 4, 2025` / `4 March 2025` (month names) → `2025-03-04`; year-less
     forms normalize to `MM-dd`
   - weekday names (`monday`…) → `monday`
   - the same canonical form merging repeated mentions.
4. **Times** — `\bHH:MM(:SS)?(am|pm)?\b` and `\bH(am|pm)\b`, normalized to 24h
   `HH:MM` (`10:30 AM` → `10:30`, `2pm` → `14:00`). Invalid hours/minutes are
   rejected.
5. **Places** — longest-first phrase matching against a fixed location lexicon
   (garden, hospital, living room, parking lot, nursing home, …). Phrases
   consume both tokens so parts are not re-tagged.
6. **Actions** — a surface-form → base-verb map (`visited`/`visit`/`visits` →
   `visit`, `went` → `go`, `took` → `take`, …) so verb inflections deduplicate.
7. **People** — capitalized-word runs over the **original-case** text. A run of
   2+ capitalized non-excluded words is always a person (`Dr Watson`); a single
   capitalized word is a person only mid-sentence (`met Mary`, but not the
   sentence-initial `Garden`). Stop words and lexicon words (including verbs
   like `Called`) never start a name.
8. **Topics / unknown** — every remaining significant token (≥3 letters, not a
   stop word, not numeric, not a month/day) becomes `TOPIC`; tokens carrying
   digits become `UNKNOWN` and appear in the index only.

All terms are accumulated in insertion-ordered maps (so first-seen wins for
display casing), then sorted **mentions desc, value asc** for deterministic
output.

## Regex strategy

| Pattern | Purpose | Normalized form |
| ------- | ------- | --------------- |
| `\b(\d{4})-(\d{1,2})-(\d{1,2})\b` | ISO date | `yyyy-MM-dd` |
| `\b(\d{1,2})/(\d{1,2})/(\d{2,4})\b` | Slash date | `yyyy-MM-dd` |
| `\b(month)\s+dd(, yyyy)?\b` | Month-first date | `yyyy-MM-dd` / `MM-dd` |
| `\bdd( month)(, yyyy)?\b` | Day-first date | `yyyy-MM-dd` / `MM-dd` |
| `\b(weekday)\b` | Weekday | `monday`… |
| `\bHH:MM(:SS)?(am\|pm)?\b` | Clock time | 24h `HH:MM` |
| `\bH(am\|pm)\b` | Bare hour | 24h `HH:MM` |

All regexes are compiled once in the companion object. Month names are turned
into a single alternation ordered longest-first so `september` wins over `sep`.

## Normalization

- **Case** — everything is lowercased for matching; names keep original casing
  (`Mary Smith`, all-caps `JOHN` → `John`); dates/times are canonical.
- **Stop words** — a fixed function-word set (`the`, `was`, `at`, `today`, …)
  is filtered from topics and never starts a person run.
- **Verbs** — inflected forms collapse onto a base (`visited` → `visit`).
- **Deduplication** — a normalized term appears once; `mentions` counts every
  occurrence.
- **Determinism** — no randomness, hash-set iteration or wall-clock dependency
  feeds the output; the only non-deterministic field is `processingTimeMillis`
  (backed by an injectable clock seam).

## Performance

- **Fixed order, single text scan** — one tokenization pass feeds places,
  actions, people and topics; dates/times scan the string with compiled regexes.
- **Immutable lexicons** — stop words, places and verbs are sets/maps allocated
  once in the companion object.
- **Immutable outputs** — results, entities and keywords are `data class`
  values; the engine never mutates the input summary.

## Future NER improvements (not in this task)

- Casefold-aware person detection (mid-sentence lowercase names).
- First-name lexicon + title detection (`Dr`, `Mr`, `Mrs`, `Aunt`) to catch
  sentence-initial single names.
- Time expressions (`in the morning`, `around noon`, `last night`).
- Numeric/currency and phone/address entities.
- A proper lemmatizer or a small embedding-based NER model to replace the verb
  map and place lexicon while keeping the engine deterministic.

## Verification

- `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` — green.
- 13 new pure-JVM tests in `KeywordExtractionEngineTest` covering: empty/blank
  summary (typed `INVALID_INPUT`), stop-word-only input (valid empty result),
  repeated-word dedup, duplicate-entity merging, mixed capitalization, date,
  time and action extraction, person extraction, unknown tagging, bullet-point
  inclusion, and deterministic output.
- No LLM, no keyword-memory creation, no repositories, no Room, no search, no
  repeated-question logic, no persistence, no dependency changes.
- No `TODO` / `FIXME` markers introduced.
