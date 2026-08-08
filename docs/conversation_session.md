# Conversation Session (Task 3.3)

> Milestone 3 — Task 3.3 (Conversation Session)
>
> This task **coordinates the audio capture pipeline with the speech
> recognition engine**. It does not implement Gemma, summarization, keyword
> extraction, memory creation, Room, repositories, or persistence.

## Scope

| In scope (this task)                                    | Explicitly out of scope |
| ------------------------------------------------------- | ----------------------- |
| `feature/conversation/session/` coordinator package     | Gemma / summarization   |
| Wire `AudioRecorder` → `SpeechRecognitionEngine`        | Keyword extraction      |
| Start / pause / resume / stop a conversation            | Memory creation         |
| Expose `Flow<SpeechTranscript>` + state + elapsed       | Room / repositories     |
| Live-transcript capture screen                          | Persistence             |

## Architecture

```
ConversationCaptureScreen ──► ConversationCaptureViewModel ──► ConversationController
                                                                    │
                                                                    ▼
                                                              ConversationSession
                                                                    │
                          ┌─────────────────────────────────────────┤
                          ▼                                         ▼
                   AudioRecorder (Task 3.1)              SpeechRecognitionEngine (Task 3.2)
                          │                                         │
                          └───────── Flow<PCMChunk> ────────────────┘
                                     (one recognize() collection per session)
```

| Component | Responsibility |
| --------- | -------------- |
| `ConversationSession` (interface) | Session API: `start` / `pause` / `resume` / `stop`; exposes `state: StateFlow<ConversationState>`, `elapsedMillis: StateFlow<Long>`, `transcripts: Flow<SpeechTranscript>`, `events: Flow<ConversationEvent>`. |
| `ConversationSessionImpl` | `@Singleton`, `@Inject(AudioRecorder, SpeechRecognitionEngine)`. Owns the session scope, subscribes to the recorder's PCM stream through one `engine.recognize(...)` collection, forwards partials/finals, tracks monotonic elapsed time, terminates cleanly on stop/error. |
| `ConversationState` | `IDLE → RECORDING ⇄ PAUSED → STOPPED`. |
| `ConversationEvent` | One-shot notifications: `SessionStarted` / `Paused` / `Resumed` / `Stopped` / `Error(ConversationException)`. |
| `ConversationException` | Single typed hierarchy for the feature, wrapping recorder failures (`PERMISSION_NOT_GRANTED`, `AUDIO_FOCUS_DENIED`, `INITIALIZATION_FAILURE`, `READ_FAILURE`) and recognizer failures (`RECOGNITION_UNAVAILABLE`, `RECOGNITION_FAILURE`), plus `INVALID_STATE`. |
| `ConversationController` | `@Singleton` coordinator the UI talks to. Passes `state`/`elapsedMillis` through, assembles `liveTranscript` (finalized segments + live tail), surfaces `errorMessage`, and finalizes each ended session into an immutable `ConversationArtifact` (Task 3.4) emitted on `artifacts` — the future summarization wiring hooks in there. |
| `TranscriptAssembler` | Internal display-only helper: finals accumulate, a partial replaces only the live tail. |

## Lifecycle

A session moves through `IDLE → RECORDING ⇄ PAUSED → STOPPED`; `start()` is
valid from `IDLE` (first session) and `STOPPED` (a new session).

- **`start()`** — validates state, opens the microphone (`AudioRecorder.start`,
  may throw a typed `ConversationException` wrapping a missing permission /
  denied focus / init failure), creates the session scope, sets `RECORDING`,
  resets the clock, and launches the recognition collection.
- **`pause()` / `resume()`** — delegate to the recorder (the mic stays open)
  and move between `RECORDING` and `PAUSED`. Pausing the recorder stops chunk
  production, which suspends the recognizer without ending the session; the
  single `recognize(...)` collection stays alive across both.
- **`stop()`** — releases the microphone, freezes the elapsed clock, cancels
  the session scope (killing recognition + the ticker), and moves to `STOPPED`.
  Idempotent when already `IDLE`/`STOPPED`.
- **Recognition failure** — the engine emits `SpeechRecognitionResult.Error`
  then completes. The session treats this as fatal: it releases the mic,
  collapses to `STOPPED`, and emits `ConversationEvent.Error`. Recording any
  longer would produce no transcripts.
- **Command errors** are thrown synchronously to the caller; the controller
  converts them into `errorMessage` so the ViewModel needs no try/catch.
- **Leaving the screen** — `ConversationCaptureViewModel.onCleared()` calls
  `controller.stop()`, so navigation away mid-session never leaks the mic.

## Coroutine ownership

```
ConversationSessionImpl
├── sessionScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)  ← created per start()
│   ├── recognitionJob : engine.recognize(recorder.audioStream).collect { ... }
│   └── tickerJob      : while(isActive) { elapsedMillis.value = clock() - startedAt; delay(100) }
└── stop() / recognition error → scope.cancel()  → both jobs die together
```

- The session creates a **fresh scope per `start()`** and cancels it on every
  exit path (`stop()` or a recognition error). A cancelled scope guarantees the
  recognition collection and the ticker are terminated together.
- No coroutine is ever leaked: `stop()` is called from the ViewModel's
  `onCleared`, from the audio-focus-loss path inside the recorder, and from the
  session itself on recognition failure.
- `ConversationController` owns its own `SupervisorJob()` scope for the two
  long-lived collectors (`events`, `transcripts`) that feed `liveTranscript`
  and `errorMessage`.
- **No main-thread work**: `Dispatchers.Default` for session coroutines and
  recognition; the recorder reads PCM on `Dispatchers.IO` (Task 3.1). The
  session's synchronous commands only mutate `StateFlow`s and start coroutines.

## Flow ownership

| Flow | Owner | Producer | Consumer |
| ---- | ----- | -------- | -------- |
| `recorder.audioStream: Flow<PCMChunk>` | `AudioRecorderImpl` (hot, DROP_OLDEST) | microphone read loop | the session's `recognize(...)` collection |
| `engine.recognize(audio)` | cold, one session per collection | Vosk engine | the session |
| `session.transcripts: Flow<SpeechTranscript>` | session (hot, buffered) | recognition collection | `ConversationController` → UI |
| `session.events: Flow<ConversationEvent>` | session (hot, buffered) | session commands / recognition errors | `ConversationController` → UI |
| `session.state` / `elapsedMillis` | session (`StateFlow`) | session | controller → ViewModel → screen |

The recorder's PCM stream is **process-wide** and never completes, so the
session never waits on a natural end-of-stream final; `stop()` cancels the
collection instead. Pausing the recorder starves the recognizer of input,
which is how pause/resume flow through without touching the engine.

## Cancellation

- Cancelling the session scope propagates into the `recognize(...)` collection.
  `kotlinx.coroutines` treats the resulting `CancellationException` as normal
  cancellation; the Vosk engine's catch-all cannot mask it because re-emission
  into a cancelled collector throws immediately, so the flow completes as
  cancelled and the engine's `Mutex` is released.
- `AudioRecorder.stop()` releases the `AudioRecord` and abandons audio focus
  (Task 3.1) — every exit path goes through it.

## Future summarization integration (not in this task)

```
ConversationSession.transcripts ──► ConversationController (collecting)
        └─ ConversationBuilder → ConversationArtifact      (Task 3.4)
                                        ├─ GemmaSummarizationEngine.summarize(fullTranscript)  (later)
                                        ├─ KeywordExtractionEngine.extractKeywords(...)         (later)
                                        └─ persist ConversationSummary → memories              (later, Room)
```

Since Task 3.4 the controller finalizes every ended session (stop **or**
recognition error) into a completed `ConversationArtifact` on its `artifacts`
flow — raw transcript plus metadata (see `docs/conversation_artifact.md`). The
future summarization path consumes `artifacts` without changing the session;
the session remains a pure text producer.

## Verification

- `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` — green.
- No Gemma, no summarization, no keyword extraction, no memory creation, no
  Room, no repositories, no persistence, no dependency changes.
- No `TODO` / `FIXME` markers introduced.
