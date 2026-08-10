# Conversation → Memory Pipeline

Task 4.7 wires the existing Milestone 4 pieces into one **orchestration**: a
completed `ConversationArtifact` becomes a persisted memory in the `memories`
table. The pipeline is pure coordination — it reimplements none of the engines,
creates no new repository or DAO, and changes no schema.

**Source:** `core/memory/pipeline/` (production) + pure-JVM tests.

| File | Responsibility |
| ---- | -------------- |
| `ConversationMemoryPipeline` | Interface: `suspend fun process(artifact, metadata): ConversationMemoryPipelineResult`. |
| `ConversationMemoryPipelineImpl` | Default implementation. Orchestrates summarize → extract → build → persist in a fixed order. |
| `ConversationMemoryPipelineResult` | `conversationId`, `startTime`, `endTime`, `durationMillis`, `language` (provenance) + the persisted `MemoryEntity`. |
| `ConversationMemoryPipelineException` | Typed failure carrying the failing `Stage` and the original failure as `cause`. |

Bound in the existing `di/MemoryModule` (no new DI module).

## Purpose

The audit (debt §8) called out that the STT → summarize → extract → build →
persist path had **no caller**; the conversation flow stopped at an artifact.
This task supplies that consumer at the engine level: any caller holding a
`ConversationArtifact` (for example `ConversationController.artifacts`) can now
produce and persist a memory with one `suspend` call.

## Architecture

```
ConversationArtifact
        │
        ▼
SummarizationEngine.summarize(artifact)            (Task 4.1)
        │  ConversationSummary
        ▼
KeywordExtractionEngine.extract(summary)           (Task 4.2)
        │  KeywordExtractionResult
        ▼
MemoryBuilder.build(summary, keywords, metadata)   (Task 4.3)
        │  MemoryDraft
        ▼
MemoryMapper.toEntity(draft)                       (Task 4.4)
        │  MemoryEntity
        ▼
MemoryRepository.insert(entity)                    (Task 4.4)
        │
        ▼
ConversationMemoryPipelineResult
```

Injected dependencies (exactly four, matching production wiring):

- `com.smritilens.re_lens.core.memory.SummarizationEngine` — **not**
  `core.ai.contracts.SummarizationEngine` (a different, legacy contract that
  returns `OperationResult`; both interfaces exist, so the import matters).
- `com.smritilens.re_lens.core.memory.KeywordExtractionEngine`
- `com.smritilens.re_lens.core.memory.builder.MemoryBuilder`
- `com.smritilens.re_lens.domain.repository.MemoryRepository`

`MemoryMapper` is used as its existing `object`; no repository, DAO or Room
access is added by the pipeline.

## Exact execution order

1. The artifact is handed to `summarizationEngine.summarize(artifact)`.
2. On a `SummarizationResult.Success`, the summary is handed to
   `keywordExtractionEngine.extract(summary)`.
3. The summary, keyword result and the caller's `MemoryBuildMetadata` are handed
   to `memoryBuilder.build(summary, keywords, metadata)`.
4. The resulting `MemoryDraft` is converted with `MemoryMapper.toEntity(draft)`.
5. `memoryRepository.insert(entity)` persists it.
6. The mapped `MemoryEntity` plus the artifact's provenance (`conversationId`,
   `startTime`, `endTime`, `durationMillis`, `language`) is returned.

The order is deterministic and short-circuits: a failed stage stops the
pipeline before any later stage (especially persistence) runs.

## Failure normalization

| Stage | Trigger | Pipeline exception stage | Cause |
| ----  | ------- | ------------------------ | ----- |
| Summarization | `SummarizationResult.Failure` | `SUMMARIZATION` | the `SummarizationException` |
| Keyword extraction | `KeywordExtractionException` thrown | `KEYWORD_EXTRACTION` | the original exception |
| Memory build | `MemoryBuildResult.Failure` | `MEMORY_BUILD` | the `MemoryBuildException` |
| Persistence | `MemoryRepository.insert` throws | `PERSISTENCE` | the original exception |

Every stage preserves the original failure as `cause`, so callers always know
both which stage failed and why. A failed stage never produces a success
result — persistence success is reported only by the success path.

## Cancellation behavior

`CancellationException` is **never** converted into a
`ConversationMemoryPipelineException`. All stage wrappers rethrow it unchanged
(`catch (e: CancellationException) throw e` before any broad `catch`), so callers
observe genuine cancellation exactly as the coroutine framework expects.

## Metadata mapping

The artifact carries no person id, location, importance, or positive flag — the
inspection confirmed none of the `ConversationArtifact` fields can populate
`MemoryBuildMetadata`. Therefore **metadata is an explicit pipeline input** and
is passed to the builder unchanged (the same instance). Nothing is derived or
invented from the artifact.

## Unknown-person behavior

No special logic. `metadata.personId` flows to the builder unchanged, and the
existing builder semantics are authoritative:

- `personId == null` → `isPendingReview = true`
- blank non-null `personId` → `MemoryBuildException.INVALID_PERSON_ID` → the
  pipeline surfaces it as `MEMORY_BUILD`.

## Persistence behavior

- Conversion uses the existing `MemoryMapper.toEntity(draft)`; `MemoryEntity`,
  the schema, and the migration set are untouched.
- `MemoryRepository.insert` returns a `Long` **rowid**. That rowid is
  intentionally not exposed as the memory identity; the authoritative identity
  is `result.memory.memoryId` (the generated `String` from the builder's
  `MemoryIdGenerator`).
- No `getById` read-back is performed — the mapped entity is the exact row
  content already inserted and is returned directly.

## Provenance fields

`conversationId`, `startTime`, `endTime`, `durationMillis` and `language` are
carried on the result **for traceability only**. `MemoryEntity` has no columns
for them, so they are intentionally not persisted — no duplicate timestamps and
no second conversation id are introduced into `memories`. The single memory
timestamp remains `MemoryDraft.dateTime` (from the summary's `generatedAt`).

## Idempotency limitation

`MemoryEntity` has no conversation-derived dedup key — only the generated
`memoryId`. Processing the same `ConversationArtifact` twice therefore creates
two memories. The pipeline performs **no deduplication** and the database is not
redesigned; eliminating this would require a schema addition (a conversation
key / unique index) and is documented as **future hardening**.

## Threading

The pipeline is `suspend` and owns no `CoroutineScope` and no dispatcher: the
caller owns the coroutine lifecycle. It adds no `withContext` hop — the
summarization engine runs inference off the main thread internally, keyword
extraction and building are fast pure functions, and repository inserts
delegate to Room's own executors. No main-thread blocking is introduced.

## Testing

`core/memory/pipeline/ConversationMemoryPipelineTest` is pure JVM and uses
recording fakes for the four injected contracts (no mocking framework, no Room).
Coverage includes:

- happy path: persisted entity + provenance + mapped-entity equality at `insert`
- exact argument flow through every stage (`artifact` → summary → keywords +
  metadata → mapped entity)
- memory identity from `memoryId`, not the repository rowid
- all four stage failures map to the correct `Stage` with the original `cause`
- persistence is never attempted after a summarization / keyword / build failure
- unknown-person (`isPendingReview = true`) and known-person flows through the
  real `MemoryBuilderImpl`
- metadata passthrough (person, location, importance, source, positive flag)
- provenance preservation
- empty-transcript behavior follows the existing `SummarizationEngine` contract
  (`INVALID_INPUT` → `SUMMARIZATION`)
- cancellation propagates unchanged from both the model stage and persistence
- deterministic execution order (`summarize → extract → build → insert`)
- duplicate execution creates two memories (idempotency documented, not solved)

## Future UI integration

The end-to-end wiring of a real conversation still has one gap: nothing yet
collects `ConversationController.artifacts` and calls `process`. A future
consumer (a use case or the conversation feature) will observe that flow, supply
a resolved `MemoryBuildMetadata`, invoke the pipeline off the main thread, and
surface `ConversationMemoryPipelineException` (e.g. via the existing snackbar
error channel). The pipeline is intentionally engine-level so that any such
consumer can adopt it without touching the orchestrators above.