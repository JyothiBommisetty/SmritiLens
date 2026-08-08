# Conversation Artifact (Task 3.4)

> Milestone 3 — Task 3.4 (Conversation Artifact)
>
> This task turns a completed conversation into an **immutable artifact** —
> raw transcript plus metadata. It does not implement Gemma, summarization,
> keyword extraction, memory creation, Room, repositories, or persistence.

## Scope

| In scope (this task)                                | Explicitly out of scope |
| --------------------------------------------------- | ----------------------- |
| `core/conversation/` artifact package               | Gemma / summarization   |
| `ConversationArtifact` + metadata + language        | Keyword extraction      |
| `ConversationBuilder` (transcript → artifact)       | Memory creation         |
| `ConversationController` emits an artifact on stop  | Room / repositories     |
| Typed `ConversationArtifactException`               | Persistence             |

## Architecture

```
ConversationSession ──transcripts: Flow<SpeechTranscript>──► ConversationController
                                                                    │
                                                       on SessionStopped / Error
                                                                    ▼
                                                         ConversationBuilder
                                                                    │ finish(...)
                                                                    ▼
                                                    ConversationArtifact (immutable)
                                                                    │
                                                       artifacts: Flow<ConversationArtifact>
```

| Component | Responsibility |
| --------- | -------------- |
| `ConversationArtifact` | Immutable data class for one completed conversation: `conversationId`, `startTime`, `endTime`, `durationMillis`, `fullTranscript`, `partialTranscriptHistory`, `language`, `metadata`. |
| `ConversationLanguage` | Language of the transcript — `ENGLISH` only today (Vosk `vosk-model-en-us`), the enum leaves room for future models. |
| `ConversationMetadata` | Optional descriptive container (`title`, `speaker`, `notes`) copied verbatim; no analysis. |
| `ConversationBuilder` | Per-conversation assembler: accepts `SpeechTranscript`s (partials → `partialTranscriptHistory`, finals → `fullTranscript`), tracks timing, `finish(durationMillis)` returns the artifact and locks the builder. |
| `ConversationArtifactException` | Typed builder failures: `ALREADY_COMPLETED` (accept/finish after finish), `INVALID_TIMING` (negative duration). |
| `ConversationController` | Creates a builder per `SessionStarted`, feeds every transcript in, and on `SessionStopped` **or** `Error` finalizes it and emits the completed artifact on `artifacts`. |

## Conversation lifecycle

The artifact is the output of the session lifecycle (Task 3.3):

- **`SessionStarted`** — the controller creates a fresh `ConversationBuilder`
  (it captures `conversationId`, `startTime` and the language/metadata).
- **transcripts** — every `SpeechTranscript` the session emits is fed to the
  builder:
  - a `Partial` (live hypothesis) is appended to `partialTranscriptHistory`;
  - a `Final` (finalized segment) accumulates into `fullTranscript`
    (blank segments are ignored; a space is inserted between segments).
- **`SessionStopped`** — the controller calls
  `builder.finish(session.elapsedMillis.value)`; the elapsed readout is the
  recording duration (paused time excluded), the builder stamps `endTime` from
  the wall clock, and the immutable artifact is emitted.
- **`Error`** — a recognition failure already collapsed the session to
  `STOPPED`; the controller finalizes whatever was captured (an interrupted
  session still yields an artifact — its `fullTranscript` may be empty while
  `partialTranscriptHistory` holds the hypotheses heard so far).

The builder is nulled after finalizing, so double finalization is a no-op.

## Builder responsibilities

`ConversationBuilder` is pure text assembly. It:

- records `startTime` at construction and `endTime` via an injectable clock
  (test seam; defaults to `System.currentTimeMillis()`);
- keeps `fullTranscript` from finalized segments and `partialTranscriptHistory`
  from every partial emitted (in order — later partials refine earlier ones and
  are not deduplicated);
- returns an immutable `ConversationArtifact` from `finish(durationMillis)`;
- rejects `accept`/`finish` after completion and negative durations with a
  typed `ConversationArtifactException`.

It performs **no** summarization, keyword extraction, or persistence, and it
has no knowledge of the session, recorder, recognizer, or Room.

## Artifact lifecycle

An artifact is a value: once produced it is never mutated. The controller
emits it on `artifacts: Flow<ConversationArtifact>` (hot, buffered) for future
consumers. Today the only consumer is the test suite; nothing persists it.

## Future Gemma integration (not in this task)

```
ConversationController.artifacts ──► GemmaSummarizationEngine.summarize(artifact.fullTranscript)  (later)
                                         ├─ summary
                                         └─ persist ConversationSummary → memories  (later, Room)
```

The controller now hands off a stable, typed input for summarization without
touching the session or the builder. Gemma, keyword extraction, memory
creation and persistence remain out of scope.

## Verification

- `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` — green.
- 52 pure-JVM unit tests (13 new: 9 `ConversationBuilderTest`, 4
  `ConversationControllerTest` artifact cases).
- No Gemma, no summarization, no keyword extraction, no memory creation, no
  Room, no repositories, no persistence, no dependency changes.
- No `TODO` / `FIXME` markers introduced.
