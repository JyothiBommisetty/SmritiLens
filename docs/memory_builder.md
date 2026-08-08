# Memory Builder (Task 4.3)

> Milestone 4 — Task 4.3 (Memory Builder)
>
> This task builds the domain-level `MemoryBuilder` in
> `core/memory/builder/`. It converts a Task 4.1 `ConversationSummary` plus a
> Task 4.2 `KeywordExtractionResult` into an immutable `MemoryDraft`. It
> **never persists anything** — no Room, DAO, repository, Firebase, camera,
> Vosk, Gemma or UI. The schema is not touched; persistence is Task 4.4.

## Scope

| In scope (this task)                    | Explicitly out of scope           |
| --------------------------------------- | --------------------------------- |
| `core/memory/builder/` package          | Memory creation persistence       |
| `MemoryBuilder` (summary + keywords → `MemoryDraft`) | Room DAO calls          |
| `MemoryBuilderImpl` (deterministic)     | Repository implementation         |
| `MemoryDraft`, `MemoryBuildResult`, `MemoryBuildException` | Firebase / Firestore |
| `MemoryIdGenerator` (DI seam)           | `MemorySearchEngine`              |
| Dagger bindings in `MemoryModule`       | Schema / database changes         |

## Architecture

```
ConversationSummary (Task 4.1)   KeywordExtractionResult (Task 4.2)
        │                                │
        └──────────────┬─────────────────┘
                       ▼
              MemoryBuilder  (interface)
                       │  MemoryBuilderImpl
                       │     │ validate (source → title → summary → person → score)
                       │     │ id = MemoryIdGenerator.generate()
                       │     │ keywords = distinct().sorted() of the keyword index
                       │     │ dateTime = generatedAt (UTC) → LocalDateTime
                       │     │ sourceType = CONVERSATION
                       │     │ isPendingReview = (personId == null)
                       ▼
                  MemoryDraft  (immutable)
                       │
                       └──►  Task 4.4 repository → MemoryEntity  (NOT this task)
```

| Component | Responsibility |
| --------- | -------------- |
| `MemoryBuilder` | Contract: `fun build(summary, keywords, metadata): MemoryBuildResult`. Pure, no IO, no persistence. |
| `MemoryBuilderImpl` | `@Singleton` deterministic implementation; validation in a fixed order; pins `CONVERSATION`; applies `DEFAULT_IMPORTANCE_SCORE`. |
| `MemoryDraft` | Immutable result carrying everything a future `MemoryEntity` needs. |
| `MemoryBuildMetadata` | Optional context: `personId`, `location`, `importanceScore`, `sourceType`, `isPositiveMemory` (all with neutral defaults). |
| `MemoryBuildResult` | Sealed outcome: `Success(draft)` / `Failure(error)` — expected failures are values. |
| `MemoryBuildException` | Typed failures: `EMPTY_SUMMARY`, `MISSING_TITLE`, `INVALID_IMPORTANCE_SCORE`, `INVALID_PERSON_ID`, `UNSUPPORTED_SOURCE`. |
| `MemoryIdGenerator` | `fun interface` behind unique IDs so tests stay deterministic. |
| `UuidMemoryIdGenerator` | Production generator: `UUID.randomUUID().toString()`, matching app-wide ID convention. |

## Input

- `ConversationSummary` — `title`, `summary`, `generatedAt` are used
  (`bulletPoints` are not part of a draft).
- `KeywordExtractionResult` — the flat `keywords` index is converted into the
  searchable keyword representation.
- `MemoryBuildMetadata` (all optional) — `personId`, `location`,
  `importanceScore`, `sourceType`, `isPositiveMemory`.

## Output — `MemoryDraft`

| Field               | Source / rule                                             |
| ------------------- | --------------------------------------------------------- |
| `memoryId`          | `MemoryIdGenerator.generate()` (the only variable field)  |
| `personId`          | `metadata.personId` (preserved, `null` when unknown)      |
| `title`             | `ConversationSummary.title` (trimmed)                     |
| `summary`           | `ConversationSummary.summary` (trimmed)                   |
| `keywords`          | keyword index words, `distinct().sorted()`                |
| `dateTime`          | `ConversationSummary.generatedAt` (UTC ms) → `LocalDateTime` |
| `location`          | `metadata.location`                                       |
| `importanceScore`   | `metadata.importanceScore` or `0.5f` (default)            |
| `sourceType`        | `SourceType.CONVERSATION` (pinned)                        |
| `isPendingReview`   | `personId == null` (unresolved person)                    |
| `isPositiveMemory`  | `metadata.isPositiveMemory`                               |

## Validation

Fixed order; each returns a typed `MemoryBuildResult.Failure`:

1. `UNSUPPORTED_SOURCE` — `metadata.sourceType != SourceType.CONVERSATION`.
2. `MISSING_TITLE` — `title` is blank.
3. `EMPTY_SUMMARY` — `summary` is blank.
4. `INVALID_PERSON_ID` — `personId` supplied but blank.
5. `INVALID_IMPORTANCE_SCORE` — `importanceScore` outside `0f..1f`.

An **empty keyword result is valid** (a memory with no searchable terms is
still a memory).

## Determinism

For the same inputs the builder returns equivalent drafts; the only
intentionally variable field is `memoryId` (seeded by the injected
`MemoryIdGenerator`). The conversation timestamp is preserved from the input —
the builder needs no clock seam, because nothing is stamped with "now".

## Relationship with `MemoryEntity`

`MemoryDraft` mirrors the read-only `memories` table shape (reference only, the
schema is not touched):

```
MemoryEntity(
  memoryId: String,            ← MemoryDraft.memoryId
  personId: String?,           ← MemoryDraft.personId
  summary: String,             ← MemoryDraft.summary            (no title column today)
  keywords: List<String>,      ← MemoryDraft.keywords
  dateTime: LocalDateTime,     ← MemoryDraft.dateTime
  location: String?,           ← MemoryDraft.location
  importanceScore: Float?,     ← MemoryDraft.importanceScore
  sourceType: SourceType,      ← MemoryDraft.sourceType
  isPendingReview: Boolean,    ← MemoryDraft.isPendingReview
  isPositiveMemory: Boolean?   ← MemoryDraft.isPositiveMemory
)
```

`MemoryDraft` is intentionally richer than the entity (it carries `title`), so
the future repository mapping can choose what to persist.

## Future repository integration (Task 4.4 — not this task)

```
MemoryDraft ──► MemoryRepository.insert(MemoryEntity)      (Task 4.4)
```

The builder stops at the draft on purpose. Task 4.4 will add the
`MemoryRepository` implementation that maps a `MemoryDraft` onto a
`MemoryEntity` and persists it; until then nothing leaves memory.

## Verification

- `assembleDebug` / `testDebugUnitTest` / `compileDebugAndroidTestKotlin` /
  `lintDebug` — green, 0 errors.
- 16 new pure-JVM tests in `MemoryBuilderTest` covering: normal conversation,
  summary+keywords transfer, person-id preservation, unknown → pending review,
  known → not pending, default importance, `CONVERSATION` source, positive flag,
  empty keywords, empty summary, missing title, invalid importance, invalid
  person id, non-conversation source, and deterministic builds (fixed and
  varying ID generators).
- No Room, DAO, repository, Firebase, camera, Vosk, Gemma, UI or schema
  changes; no dependency changes; no `TODO`/`FIXME`/`XXX` markers.
