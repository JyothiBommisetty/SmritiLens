# RElens — AI Architecture

> AI-Powered Wearable Memory Assistance System
> Milestone 0 — Task 0.3 (AI Abstraction Layer)

This document describes the abstraction layer that defines **what** the app
needs from AI without committing to **how** it is implemented. Every AI
capability is expressed as an interface in `core/ai/contracts`; no AI engine
(FaceNet, Vosk, Gemma, ML Kit, CameraX, Firebase) is implemented in this
milestone.

## Design Goals

1. **Decouple features from AI vendors.** Features depend only on `core/ai`
   interfaces, so engines can be swapped (or run on-device vs. cloud) without
   touching feature code.
2. **Compile-time safety.** All engine methods return `OperationResult<T>`
   instead of throwing, so callers are forced to handle success, error, and
   loading states.
3. **Suspend-first API.** Engines perform slow work (inference, transcription,
   summarization); every method is `suspend` so calls are coroutine-friendly
   and never block the UI thread.
4. **No fake logic.** Placeholder engines exist solely to let features compile
   against the contracts; they throw `UnsupportedOperationException("Not
   implemented yet.")` and never return fabricated results.

## Package Layout

```
core/ai/
├── contracts/            # 7 engine interfaces
├── models/               # 10 immutable I/O data classes
├── exceptions/           # Sealed AIError hierarchy (base + 5 subtypes)
└── placeholder/          # 5 throwing placeholder engines
```

`core/common/OperationResult` is shared by all layers, not just AI:

```kotlin
sealed interface OperationResult<out T> {
    data class Success<T>(val data: T) : OperationResult<T>
    data class Error(val message: String, val cause: Throwable? = null) : OperationResult<Nothing>
    data object Loading : OperationResult<Nothing>
}
```

- `Loading` is used for in-flight UI states.
- `Error` carries a user-facing message and the optional cause.
- `Success<T>` carries the typed payload.
- `T` is covariant (`out`), so `OperationResult<Nothing>` is assignable to any
  `OperationResult<T>`.

## Contracts (`core/ai/contracts`)

| Interface                | Method(s)                                                                 | Purpose                                        |
| ------------------------ | ------------------------------------------------------------------------- | ---------------------------------------------- |
| `FaceRecognitionEngine`  | `generateEmbedding(snapshotPath)`                                         | Produce a face embedding for enrolment         |
|                          | `recognize(snapshotPath)`                                                 | Match a snapshot against known faces           |
| `SpeechRecognitionEngine`| `recognizeSpeech(audioFilePath)`                                          | Convert speech audio to text (STT)             |
| `SummarizationEngine`    | `summarize(transcript)`                                                   | Condense a conversation into a summary         |
| `KeywordExtractionEngine`| `extractKeywords(text)`                                                   | Pull weighted keywords from text               |
| `MemorySearchEngine`     | `search(query: MemorySearchQuery)`                                        | Semantic search over stored memories           |
| `ReminderEngine`         | `extractReminder(transcript)`                                             | Derive a reminder draft from an utterance      |
| `SyncEngine`             | `sync(patientDeviceId, caregiverDeviceId)`                                | Reconcile data across paired devices           |

All methods are `suspend` and return `OperationResult<T>`.

## Models (`core/ai/models`)

Immutable data classes carrying engine input/output. They reference only the
Kotlin stdlib, `java.time.LocalDateTime`, and the shared enums in `core/model`
(`CaptureAngle`, `ReminderStatus`, `SourceType`, `CaregiverStatus`, ...) — they
never reference Room entities.

| Model                   | Purpose                                              | Key fields                                   |
| ----------------------- | ---------------------------------------------------- | -------------------------------------------- |
| `RecognizedPerson`      | A known person matched from a snapshot               | personId, name, relationship, confidenceScore, captureAngle |
| `UnknownPerson`         | A face with no known match                           | unknownPersonId, snapshotPath, faceEmbedding, confidenceScore, contextKeywords |
| `RecognitionResult`     | Full output of one recognition pass                  | snapshotPath, recognizedPeople, unknownPeople|
| `SpeechTranscript`      | One transcribed utterance                            | text, confidence, isFinal                    |
| `ConversationSummary`   | Summarized conversation                              | summary, keyPoints, keywords                 |
| `ExtractedKeyword`      | A weighted keyword                                   | keyword, weight                              |
| `MemorySearchQuery`     | Input to a memory search                             | query, keywords, limit                       |
| `MemorySearchResult`    | One matching memory                                  | memoryId, summary, relevanceScore, matchedKeywords |
| `ReminderResult`        | AI-drafted reminder (persisted later)                | title, description, scheduledTime            |
| `SyncResult`            | Outcome of a device sync                             | lastSyncedAt, itemsSynced, conflictsResolved |

`UnknownPerson` is intentionally a distinct type from the Room
`UnknownPersonEntity` (domain model vs. data entity).

## Exceptions (`core/ai/exceptions`)

```kotlin
sealed class AIError(message: String, cause: Throwable? = null) : Exception(...)

class RecognitionError(message, cause?)          : AIError()
class SpeechRecognitionError(message, cause?)    : AIError()
class SummarizationError(message, cause?)        : AIError()
class SearchError(message, cause?)               : AIError()
class SyncError(message, cause?)                 : AIError()
```

Engine implementations throw the matching subtype on failure; the
`OperationResult.Error` wrapper is the boundary-level representation and the
exception remains available as `cause` for diagnostics.

## Placeholders (`core/ai/placeholder`)

`PlaceholderFaceRecognitionEngine`, `PlaceholderSpeechRecognitionEngine`,
`PlaceholderSummarizationEngine`, `PlaceholderKeywordExtractionEngine`, and
`PlaceholderMemorySearchEngine` implement the contracts and throw
`UnsupportedOperationException("Not implemented yet.")` from every method.
They are not wired into Hilt yet; real engines will replace them and be bound
in a new `core/ai` DI module.

## Data Flow

```
Feature layer                       core/ai (contracts)               Engine impl (future)
─────────────────                   ─────────────────────             ──────────────────────
CameraViewModel ──snapshotPath──►   FaceRecognitionEngine ──►         FaceNet/ML Kit engine
                                      │ recognize()                      │
                                      │                     embeddings ──► FaceEmbeddingRepository
                                      │                    known faces ──► PersonRepository
                                      ▼                                  │
                                   RecognitionResult ◄───────────────────┘
                                      │
MemoryViewModel ──query──►          MemorySearchEngine ──►               Gemma/embedding engine
                                      │ search() ──► MemoryRepository (memories + keywords)
                                      ▼
                                   List<MemorySearchResult>
```

Real implementations are expected to:

1. Implement the contract in `core/ai/placeholder`'s sibling package (e.g.
   `core/ai/impl/`), depending on the domain/data repositories they need.
2. Map between `core/ai/models` and repository entity types.
3. Be bound via Hilt so features keep depending on the interface only.

## Implementation Plan (future milestones)

| Capability             | Expected engine            | Notes                                        |
| ---------------------- | -------------------------- | -------------------------------------------- |
| Face detection/embedding | MediaPipe / ML Kit FaceMesh + FaceNet embedding | 512-d embedding stored via `FaceEmbeddingEntity` (BLOB) |
| Face matching          | Cosine similarity over stored `FaceEmbeddingEntity` rows | Angle-aware (CaptureAngle) matching          |
| Speech-to-text         | Vosk (on-device, offline)  | English + Telugu; incremental `isFinal`       |
| Summarization + keywords | Gemma (on-device LLM)    | Produces `ConversationSummary` + `ExtractedKeyword` list |
| Memory search          | Embedding-based retrieval over `MemoryEntity.keywords` | Ranks `MemorySearchResult` by relevance      |
| Reminder extraction    | Gemma + rules fallback    | Output `ReminderResult` then persist via `ReminderRepository` |
| Device sync            | SmritiLens backend / P2P   | Uses `PairConfigEntity`; returns `SyncResult` |

No changes to the existing Room entities, DAOs, repositories, navigation,
theme, or Gradle configuration are required to implement any of the above.

## Verification

| Check                                        | Result |
| -------------------------------------------- | ------ |
| `./gradlew :app:assembleDebug`               | PASS   |
| `./gradlew :app:testDebugUnitTest`           | PASS   |
| `./gradlew :app:compileDebugAndroidTestKotlin` | PASS |
| `./gradlew :app:lintDebug`                   | PASS (0 errors; only pre-existing informational `UseTomlInstead`) |
| No TODO / FIXME comments in `core/ai`        | PASS   |
| No dependency changes for Task 0.3           | PASS   |
