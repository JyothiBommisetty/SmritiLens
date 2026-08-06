# RElens — AI Architecture

> AI-Powered Wearable Memory Assistance System
> Milestone 0 — Task 0.3 (AI Abstraction Layer)
> Milestone 2 — Task 2.4 (FaceNet Embedding Pipeline)
> Milestone 2 — Task 2.5 (Speech Recognition Pipeline)
> Milestone 2 — Task 3.1 (Local LLM Summarization Pipeline)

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

## FaceNet Embedding Pipeline (Task 2.4)

Task 2.4 establishes the **embedding pipeline only** — the production
architecture that will later power enrolment and recognition. It deliberately
does **not** implement recognition, matching, cosine similarity, or Room
access.

### New components (`core/ai/impl/`)

- **`FaceEmbeddingEngine`** (interface, `core/ai/contracts`) —
  `generateEmbedding(snapshotPath): OperationResult<FaceEmbeddingResult>`.
  Distinct from `FaceRecognitionEngine`: embeddings are the foundation;
  recognition builds on them in a later task.
- **`FaceEmbeddingResult`** (model, `core/ai/models`) — `snapshotPath`,
  `embedding: FloatArray`, `modelName`, `embeddingDimension`, `generatedAt`.
  Only ever produced by real model inference — never fabricated.
- **`TFLiteFaceEmbeddingEngine`** — `@Singleton` implementation of
  `FaceEmbeddingEngine`; runs inference on `Dispatchers.Default` (off the main
  thread) and delegates to `FaceEmbeddingGenerator`.
- **`FaceModelLoader`** — loads `face_embedding.tflite` from `assets` into an
  `org.tensorflow.lite.Interpreter` (lazy, once, thread-safe). Returns `null`
  when the asset is absent; a corrupt model throws `ModelLoadError`.
- **`FacePreprocessor`** — decodes the snapshot, center-crops to a square,
  scales to `160×160`, and builds a `[1, 160, 160, 3]` float tensor normalized
  to `[-1, 1]` (standard FaceNet preprocessing).
- **`FaceEmbeddingGenerator`** — orchestrates load → preprocess → run,
  returning a typed result. A missing model maps to
  `ModelNotAvailableError`; undecodable snapshots and inference failures map
  to generic `OperationResult.Error`.

### Typed model-missing behavior

When `face_embedding.tflite` is not bundled (it is an optional asset, not part
of the repo), the pipeline returns:

```
OperationResult.Error(
    message = "FaceNet model is not available. Add face_embedding.tflite to assets.",
    cause = ModelNotAvailableError("Missing model asset face_embedding.tflite.")
)
```

`ModelNotAvailableError` is a new subtype of `AIError` in
`core/ai/exceptions`. No crash, no fake embedding.

### Dependency

`org.tensorflow:tensorflow-lite:2.16.1` was added to the version catalog and
`app/build.gradle.kts` (approved). TensorFlow Lite artifacts stay isolated to
`core/ai/impl` — no other layer imports `org.tensorflow.*`.

### Deliberately out of scope (next task)

- Cosine similarity / embedding matching
- Recognition (`FaceRecognitionEngine.recognize`) and enrolment
- Room/repository access
- Face cropping from detection results (whole snapshot is used for now)

## Speech Recognition Pipeline (Task 2.5)

Task 2.5 implements the on-device, offline **speech-to-text** pipeline via
Vosk. Like Task 2.4 it is engine-only and independent: it does **not** connect
to the UI, repositories, or workflows yet, and it never fabricates a
transcript — a missing model always surfaces a typed error via
`OperationResult`.

### New components

- **`SpeechModelLoader`** (`core/ai/impl`) — resolves and owns the Vosk model.
  It checks (1) a runtime model directory at `filesDir/{INTERNAL_MODEL_DIR}`
  (`vosk-model`) or (2) a bundled model under `assets/{MODEL_ASSET_DIR}`
  (`vosk-model-en-us`), copying the asset out to internal storage on first
  use. Exposes `modelOrNull(): Model?` (`null` when absent), `isModelAvailable()`,
  `sampleRate` (16 kHz mono), and `close()`. A corrupt/invalid model throws
  `ModelLoadError`.
- **`VoskSpeechRecognitionEngine`** (`core/ai/impl`) — `@Singleton`
  implementation of `SpeechRecognitionEngine.recognizeSpeech(audioFilePath):
  OperationResult<SpeechTranscript>` on `Dispatchers.Default`. Reads the audio
  as 16 kHz mono PCM (strips a standard RIFF/WAV header when present), feeds it
  to `org.vosk.Recognizer` in 8 KB chunks, and returns the real `finalResult`
  text. A missing model maps to `ModelNotAvailableError`; an unreadable file or
  transcription failure maps to a generic `OperationResult.Error`.

### Typed model-missing behavior

When no Vosk model is present, the pipeline returns:

```
OperationResult.Error(
    message = "Vosk speech model is not available. Add a model to vosk-model-en-us or vosk-model.",
    cause = ModelNotAvailableError("Missing Vosk speech model.")
)
```

### Dependency

`com.alphacephei:vosk-android:0.3.75` was added to the version catalog and
`app/build.gradle.kts`. Vosk artifacts stay isolated to `core/ai/impl` — no
other layer imports `org.vosk.*`.

### Deliberately out of scope (next task)

- Streaming/partial-result emission (chunks are fed but partial hypotheses are
  not surfaced)
- Wiring to audio capture, the UI, or repositories
- Additional languages beyond the bundled model's

## Local LLM Summarization Pipeline (Task 3.1)

Task 3.1 implements the on-device **Gemma** summarization pipeline via MediaPipe
`LlmInference` (tasks-genai). Like Tasks 2.4 and 2.5 it is engine-only and
independent: it does **not** connect to the UI, repositories, or workflows yet,
and it never fabricates a summary — a missing model always surfaces a typed
error via `OperationResult`.

### New components

- **`GemmaModelLoader`** (`core/ai/impl`) — resolves and owns the Gemma
  `.gguf` model. It checks (1) a runtime model at `filesDir/{INTERNAL_MODEL_FILE}`
  (`gemma_model.gguf`) or (2) a bundled model under
  `assets/{MODEL_ASSET_FILE}` (`gemma_model.gguf`), copying the asset out to
  internal storage on first use. Exposes `llmOrNull(): LlmInference?` (`null`
  when absent), `isModelAvailable()`, and `close()`. A corrupt/invalid model
  throws `ModelLoadError`.
- **`GemmaSummarizationEngine`** (`core/ai/impl`) — `@Singleton`
  implementation of `SummarizationEngine.summarize(transcript):
  OperationResult<ConversationSummary>` on `Dispatchers.Default`. Builds a JSON
  prompt, calls `LlmInference.generateResponse(prompt)`, and parses the real
  model output into `ConversationSummary(summary, keyPoints, keywords)`. A
  missing model maps to `ModelNotAvailableError`; an empty transcript or a
  non-parseable/unparseable model response maps to a generic
  `OperationResult.Error`.

### Typed model-missing behavior

When no Gemma model is present, the pipeline returns:

```
OperationResult.Error(
    message = "Gemma model is not available. Add a model to assets/gemma_model.gguf.",
    cause = ModelNotAvailableError("Missing Gemma model.")
)
```

### Dependency

`com.google.mediapipe:tasks-genai:0.10.27` was added to the version catalog and
`app/build.gradle.kts`. The concrete 0.10.27 API is used (`LlmInference` +
nested `LlmInferenceOptions` builder with `setModelPath`/`setMaxTokens`/
`setMaxTopK`). MediaPipe artifacts stay isolated to `core/ai/impl` — no other
layer imports `com.google.mediapipe.tasks.genai.*`.

### Deliberately out of scope (next task)

- Wiring summarization to the UI, repositories, or workflows
- Keyword extraction (`KeywordExtractionEngine`) and reminder extraction
  (`ReminderEngine`) — these build on the same LLM in a later task
- Async/streaming generation, chat/turn history, or vision/audio inputs

## Verification

| Check                                        | Result |
| -------------------------------------------- | ------ |
| `./gradlew :app:assembleDebug`               | PASS   |
| `./gradlew :app:testDebugUnitTest`           | PASS   |
| `./gradlew :app:compileDebugAndroidTestKotlin` | PASS |
| `./gradlew :app:lintDebug`                   | PASS (0 errors; only pre-existing informational `UseTomlInstead`) |
| No TODO / FIXME comments in `core/ai`        | PASS   |
| No dependency changes for Task 0.3           | PASS   |
