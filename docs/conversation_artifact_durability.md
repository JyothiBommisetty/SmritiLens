# Conversation Artifact Durability (Task 5.8)

A finalized `ConversationArtifact` is now staged durably **before** any memory
processing, so a destroyed capture ViewModel or a process death can never
discard a completed conversation.

```
ConversationSession (SessionStopped / SessionError)
  ↓
ConversationController.finalizeArtifact()
  ↓  ConversationArtifactDurabilityCoordinator.submit(artifact, metadata)
    1. stage durably            (ConversationArtifactDurabilityStore)
    2. enqueue                 (app-lived worker channel)
  ↓
ConversationArtifactProcessor (own CoroutineScope, started at app startup)
    process → ConversationMemoryProcessor → ConversationMemoryPipeline → Room
    retry ≤ 3, backoff;  delete staged copy ONLY after "Memory saved"
```

## Durability contract

`ConversationController` is the only submitter: `SessionStopped` **and**
session `Error` both finalize the active builder and submit the artifact
(plus the `MemoryBuildMetadata` stamped by the capture screen). Submission is
synchronous and happens on the UI thread, but the staged write is a tiny JSON
file — no pipeline work runs on the UI path.

The coordinator (`ConversationArtifactDurabilityCoordinator`) is application
scoped. Its worker (`ConversationArtifactProcessor`) owns a `CoroutineScope`
(`SupervisorJob` on `Dispatchers.Default`) created in an idempotent `start()`
that runs from `MemoryAssistantApplication.onCreate()` **and** defensively from
every `submit`, so the worker is always alive exactly when an artifact needs
processing. The processor has no ViewModel/Activity owner.

## At-least-once delivery (exactly-once is NOT claimed)

`submit()` returns `Accepted` only after the artifact is durably staged. The
staged copy is deleted via `complete(conversationId)` **only** when the
pipeline reports the pinned success string `"Memory saved"`
(`ConversationMemoryProcessor.MESSAGE_SUCCESS`, pinned in
`ConversationArtifactProcessor.MEMORY_SAVED_MESSAGE`). Consequently:

- pipeline failure / retry exhaustion → the staged copy stays and the artifact
  is replayed on the next application start;
- a crash between the successful `MemoryRepository.insert` and the delete →
  the same artifact is replayed and produces a **duplicate memory**. This is
  the accepted at-least-once window (`MemoryEntity` has no dedup key and schema
  changes are out of scope); it is documented, not hidden.

## Staging format (`FileConversationArtifactDurabilityStore`)

- Directory: `File(context.filesDir, "conversation_artifact_staging")`.
- One JSON file per artifact: `{conversationId}.json` (conversationId is a
  generated UUID — unique and filename-safe).
- Writes go to `{conversationId}.json.tmp` and are renamed into place, so
  `pending()` only ever reads fully-written files.
- Private DTO mirrors (`ConversationArtifactStagingEnvelope` /
  `ConversationArtifactDto` / `ConversationMetadataDto` / `MemoryBuildMetadataDto`),
  `Json { ignoreUnknownKeys = true }`, `SourceType` stored by name with a
  safe `enumValueOrNull` fallback — forward compatible.
- Malformed/foreign files are **skipped silently** (`pending()` never crashes
  the replay). Unsafe conversation ids are rejected by `stage`
  (non-blank, ≤ 120 chars, not `.`/`..`, no `/`, `\` or NUL).

## Deduplication and retry

- `inFlight` (`ConcurrentHashMap`, keyed by `conversationId`) rejects a second
  submission of the same id for the rest of the process
  (`DuplicateRejected`), and the id stays marked after processing so a retry
  cannot double-process. A `StageFailed` result releases the guard so a later
  retry is possible.
- In-process retry: up to `MAX_ATTEMPTS = 3` with a linear backoff of
  `retryDelayMillis * attempt` (default 500 ms). Success and failure are
  surfaced as `Saved` / `Failed` statuses; `Failed` keeps the staged copy for
  the next restart.
- `CancellationException` from the pipeline is **never** swallowed or converted
  to a failure status: it propagates out of the worker unchanged, the staged
  copy is kept, and the next application start replays it.

## Status side channel

`status: StateFlow<ConversationMemoryStatus>` (`Idle` / `Processing` /
`Saved(message)` / `Failed(message)`) is a **broadcast-only** channel. The
capture ViewModel observes it to drive the existing snackbar
(`"Saving memory..."` / `"Memory saved"` / stage-safe failure strings). The UI
never controls artifact lifetime; messages are patient-safe (no stack traces,
paths or transcripts).

## DI wiring

`di/ConversationDurabilityModule` (a Hilt `object` module) binds:

- `ConversationArtifactDurabilityStore` → `FileConversationArtifactDurabilityStore`
  (`filesDir/conversation_artifact_staging`);
- `ConversationArtifactDurabilityCoordinator` →
  `ConversationArtifactProcessor(store, ConversationMemoryProcessor(pipeline))`.

`MemoryAssistantApplication` injects the coordinator and calls `start()` in
`onCreate()` (startup replay). `ConversationController` now takes the
coordinator as a constructor dependency and `ConversationCaptureViewModel`
takes it for status observation — its old `ConversationMemoryProcessor`
ownership is gone, as is the controller's `artifacts` flow.

## Testing approach

Pure JVM tests only (JUnit 4; no new dependencies, no mocking, no
coroutines-test):

- `FileConversationArtifactDurabilityStoreTest` (9 tests) — real temp
  directories: round-trip, absent directory, malformed-file skip, restart
  discovery, targeted `complete`, unknown-id no-op, unsafe-id rejection,
  no-collision between distinct ids, no-overwrite of an existing staged file.
- `ConversationArtifactProcessorTest` (11 tests) — recording fakes for the
  store and pipeline, `coroutineContext = Dispatchers.Unconfined` and
  `retryDelayMillis = 0` for determinism: stage-before-process ordering,
  success deletes the staged copy and emits `Saved`, failure keeps it and
  emits `Failed`, bounded retry then success, exhaustion keeps the file for
  the next process's replay, duplicate rejection, two distinct artifacts both
  processed, `CancellationException` not swallowed (staged copy kept, no
  Saved/Failed), startup replay of pending artifacts, processing without any
  observer, and `StageFailed` being retryable. Status transitions are observed
  through the processor's internal `onStatus` seam (a concurrently collected
  `StateFlow` conflates the rapid synchronous transitions and cannot observe
  them deterministically).
- `ConversationControllerTest` (10 tests) — the controller now submits via a
  recording fake coordinator: successful and error sessions submit exactly one
  finalized artifact, no-start submits nothing, multi-session one-submit each,
  `StageFailed` surfaces `"The conversation could not be saved."`,
  `DuplicateRejected` stays silent, and `setPendingMemoryMetadata` is carried
  into the submission.

## Intentionally deferred

- Exactly-once delivery (a dedup key on `MemoryEntity` / schema change is out
  of scope; the duplicate window is documented above).
- Pruning of stale staged files (e.g. age-based cleanup); staged files are
  deleted only on confirmed persistence, so an abandoned file is retried at
  the next start.
