# RElens — Architecture

> AI-Powered Wearable Memory Assistance System
>
> This document describes the overall architecture of the RElens (SmritiLens)
> Android app and walks through the four core product flows:
>
> 1. Patient conversation
> 2. Face recognition
> 3. Memory creation
> 4. Caregiver synchronization

## 1. System Overview

RElens is a single-module Android app (`app`) that pairs a **wearable camera**
with a **companion phone** to help a patient (typically with memory loss)
recognize people, recall moments, and stay connected to a caregiver.

The codebase follows **Clean Architecture** with strict layering. The UI lives
in `feature/*`, navigation in `navigation/`, business contracts in `domain/`,
persistence in `data/local`, and cross-cutting concerns (AI abstractions,
shared enums, design system) in `core/`.

```
MainActivity / MemoryAssistantApp
        │
        ▼
   navigation/  AppNavHost + NavRoutes (type-safe @Serializable routes)
        │  ▲
        │  │  registers destinations from each feature
        ▼  │
   feature/  12 screens, each with Screen + ViewModel + Navigation ext
        │
        ├──────────────────────────────┬───────────────────►
        ▼                              ▼
   domain/repository             core/ai (contracts) + core/ui + core/model
   (interfaces)                       │
        │                              ▼
        ▼                         core/ai/impl (real engines)
   data/repository
   (*Impl → DAO)
        │
        ▼
   data/local  Room (entities, DAOs, converters, database)

   di/  Hilt modules: DatabaseModule · CameraModule · AiModule
```

### 1.1 Layers and responsibilities

| Layer                  | Package(s)                                    | Responsibility                                              |
| ---------------------- | --------------------------------------------- | ---------------------------------------------------------- |
| Presentation           | `feature/*`, `navigation/`                     | Compose screens, ViewModels, `@Serializable` navigation    |
| Application            | root (`MainActivity`, `MemoryAssistantApp`)    | Edge-to-edge setup, theme, nav host, Hilt entry point      |
| Domain                 | `domain/repository`                            | Repository interfaces (contracts for the data layer)       |
| Data                   | `data/repository`, `data/local`                | Repository impls; Room entities, DAOs, converters, DB      |
| Cross-cutting          | `core/`                                        | `ai` contracts/impls, `common` (`OperationResult`),        |
|                        |                                               | `model` (shared enums), `ui` (design system + theme)       |
| DI                     | `di/`                                          | Hilt modules wiring DB, cameras, and AI engines            |

### 1.2 Core abstractions

- **`OperationResult<T>`** (`core/common/OperationResult.kt`) — a sealed
  interface with `Success<T>`, `Error(message, cause)`, and `Loading`. Every AI
  engine method and repository operation returns it so callers are forced to
  handle success, error, and loading states. This is the shared "currency"
  across all layers.
- **`core/ai/contracts`** — engine interfaces (`FaceRecognitionEngine`,
  `FaceEmbeddingEngine`, `SpeechRecognitionEngine`, `SummarizationEngine`,
  `KeywordExtractionEngine`, `MemorySearchEngine`, `ReminderEngine`). All
  methods are `suspend` and return `OperationResult<T>`.
- **`core/ai/impl`** — real engine implementations:
  `TFLiteFaceEmbeddingEngine`, `FaceRecognitionEngineImpl` (with
  `EmbeddingMatcher`), `VoskSpeechRecognitionEngine`,
  `GemmaSummarizationEngine`, plus their loaders and helpers.
- **`core/memory`** — domain-driven memory engines (summarization, keyword
  extraction, memory builder, search, repeated-question detection, reminder
  extraction) consumed by the conversation pipeline.
- **`core/sync`** — transport-independent sync domain (`SyncCoordinator`,
  `SyncPayloadBuilder`, `ConflictResolver`, `SyncStatusStore`) with a
  `NoSyncTransportProvider` stub.
- **`core/storage`** — `FileStorageManager` abstraction for image lifecycle.
- **`core/settings`** — `AppPreferences` / `OnboardingRouting` DataStore
  wrappers.
- **`di/`** — Hilt modules (`AiModule`, `CameraModule`, `DatabaseModule`,
  `StorageModule`, `SettingsModule`, `MemoryModule`) wiring DB, cameras,
  AI engines, and settings.

### 1.3 Tech stack (relevant to these flows)

| Concern          | Choice                                                          |
| ---------------- | --------------------------------------------------------------- |
| UI / Navigation  | Jetpack Compose (Material 3) · Navigation Compose type-safe routes |
| DI               | Hilt 2.59.2 + KSP 2.3.6                                         |
| Persistence      | Room 2.8.4 (`memory_assistant.db`, schema v2) + SQLCipher 4.9.0 encryption |
| Settings         | DataStore Preferences 1.1.7                                     |
| Camera           | CameraX 1.6.1 (`Preview` + `ImageAnalysis` + `ImageCapture`)     |
| Face detection   | ML Kit face-detection 16.1.7 (real-time, in `feature/camera`)    |
| Face embedding   | TensorFlow Lite 2.16.1 (FaceNet, `core/ai/impl`)                 |
| Face recognition | `FaceRecognitionEngineImpl` + `EmbeddingMatcher` (cosine similarity, threshold-gated) |
| Speech-to-text   | Vosk 0.3.75 (on-device, `core/ai/impl`)                          |
| Local LLM        | MediaPipe tasks-genai 0.10.27 (Gemma, `core/ai/impl`)            |
| Sync             | Transport-independent domain (`core/sync`); no network backend yet |

---

## 2. Patient Conversation Flow

### 2.1 What exists today

The conversation feature is **fully implemented** with real-time speech
recognition, durable artifact processing, and automatic memory + reminder
creation.

| Concern | Status |
| ------- | ------ |
| Route & navigation | Implemented (`ConversationRoute`, reachable from Home) |
| Screen | Real UI — start/pause/resume/stop controls, elapsed timer, live transcript |
| Speech recognition | Vosk engine (`VoskSpeechRecognitionEngine`) wired through `SpeechRecognizerWrapper` |
| Audio capture | `AudioCaptureManager` (16 kHz mono PCM, chunked via `AudioRecord`) |
| Artifact processing | `ConversationController` → `ConversationArtifactDurabilityCoordinator` (staged to disk before processing) |
| Memory creation | `ConversationMemoryProcessor` → `ConversationMemoryPipeline` → Room |
| Reminder creation | `ReminderEngine` + `ReminderMapper` → `ReminderRepository` |
| Transcript display | Real-time transcript shown in conversation UI |

### 2.2 Flow steps

1. **Splash** → auto-navigates to **Home** (`SplashViewModel` delays
   `Constants.SPLASH_DURATION_MS`, then `SplashUiState.NavigateToHome`).
2. On Home, the **"Start Conversation"** quick action invokes
   `onNavigateToConversation`.
3. `AppNavHost` maps that callback to `navController.navigate(ConversationRoute)`.
4. `ConversationCaptureViewModel` coordinates the session:
   - Start → `AudioCaptureManager.startRecording()` + `SpeechRecognizerWrapper.startListening()`
   - Pause/Resume → toggle capture + recognition
   - Stop → finalize transcript → emit `ConversationArtifact`
5. `ConversationArtifactDurabilityCoordinator` stages the artifact to disk
   (`filesDir/conversation_artifact_staging`) before any processing.
6. `ConversationArtifactProcessor` (app-lived) picks up staged artifacts:
   - `ConversationMemoryProcessor` → pipeline → Room (memory)
   - `ReminderEngine` → `ReminderMapper.toEntity()` → Room (reminder)
7. Success/failure reported back through the coordinator's status channel.

### 2.3 Key building blocks

- `SpeechRecognitionEngine.recognizeSpeech(audioFilePath)` →
  `OperationResult<SpeechTranscript>` (`text`, `confidence`, `isFinal`).
- `SummarizationEngine.summarize(transcript)` →
  `OperationResult<ConversationSummary>` (`summary`, `keyPoints`, `keywords`).
- `KeywordExtractionEngine.extractKeywords(transcript)` → keyword list.
- `MemoryBuilder.build(summary, keywords, metadata)` → `Memory`.
- `ConversationMemoryPipeline` orchestrates: summarize → extract → build → persist.
- `DeterministicReminderEngine` extracts explicit-time reminders from transcripts.
- `ConversationArtifactDurabilityCoordinator` ensures process-death resilience.
- All engines bound in `di/AiModule` and `di/MemoryModule`.

---

## 3. Face Recognition Flow

### 3.1 What exists today

Face recognition is **fully implemented** across all sub-capabilities:

| Capability                            | Status                                                        |
| ------------------------------------- | ------------------------------------------------------------- |
| **Face detection** (live, in-frame)   | ✅ Implemented + wired (`MLKitFaceDetectionEngine`)           |
| **Face capture** (photo per angle)    | ✅ Implemented + wired (`CameraViewModel` → Room + disk)      |
| **Face embedding** (FaceNet pipeline) | ✅ Implemented + consumed (`TFLiteFaceEmbeddingEngine`)       |
| **Face recognition** (`recognize`)    | ✅ Implemented (`FaceRecognitionEngineImpl` + `EmbeddingMatcher`) |
| **Embedding persistence**             | ✅ Consumed by recognition + registration pipeline            |
| **Score persistence**                 | ✅ `highestConfidenceScore` updated on match (Task 7.2)       |

### 3.2 Registration wizard (enrolment) flow

```
PeopleScreen ──personClick──► PersonDetailRoute
                                 │  "Capture Faces" (person.id, person.name)
                                 ▼
                  FaceRegistrationWizardRoute(personId, personName)
                                 │  onCapture(personId, step)
                                 ▼   (FRONT → LEFT → RIGHT → UP → DOWN)
                      CameraRoute(personId, captureAngle = step.name)
                                 │  CameraPreviewScreen
                                 │    bindPreview → FrameAnalyzer → ML Kit (overlay)
                                 │    capturePhoto → JPEG + FaceCaptureEntity
                                 ▼
                     onCaptured → popBackStack() (back to wizard)
                                 │
                                 ▼
                  wizard Preview state → onFinish → back to PersonDetail
```

Details:

1. **Wizard** (`FaceRegistrationViewModel`) is a pure UI state machine over
   `FaceCaptureStep.ALL` (`FRONT, LEFT, RIGHT, UP, DOWN`). It reads
   `personId`/`personName` from `SavedStateHandle`, advances via `onNext()`,
   rewinds via `onBack()`, and resets via `onRetake()`. Persistence happens
   elsewhere (the camera screen).
2. **Capture** (`CameraViewModel`) requires `personId` + `captureAngle` from
   `CameraRoute`. On shutter it:
   - builds `filesDir/face_captures/{personId}/` and writes
     `{ANGLE}_{timestamp}.jpg` via `CameraController.captureImage`;
   - inserts a `FaceCaptureEntity` (Room table `face_captures`, FK→`people`
     CASCADE) through `FaceCaptureRepository`.
3. **Live detection** — `CameraControllerImpl.bindPreview` binds `Preview` +
   `ImageAnalysis` (`STRATEGY_KEEP_ONLY_LATEST`). Every frame goes to
   `FrameAnalyzer` → `MLKitFaceDetectionEngine.detect` → normalized
   `DetectedFace` boxes/landmarks/head pose, drawn as a `FaceOverlay` and shown
   in a status panel ("Face Detected" + yaw/pitch/roll).

### 3.3 FaceNet embedding pipeline

```
FaceEmbeddingEngine.generateEmbedding(snapshotPath)
  └─ TFLiteFaceEmbeddingEngine        (@Singleton, Dispatchers.Default)
      └─ FaceEmbeddingGenerator
          ├─ FaceModelLoader.interpreterOrNull()   // assets/ or filesDir/
          ├─ FacePreprocessor.preprocess(path)     // [1,160,160,3] float, RGB ∈ [-1,1]
          └─ interpreter.run(..., FloatArray(512))
      └─ FaceEmbeddingResult(snapshotPath, embedding[512], modelName, dimension, generatedAt)
```

- **Input** `[1, 160, 160, 3]` float (center-cropped 160×160, `[-1, 1]`).
- **Output** `[1, 512]` float (the face embedding).
- **Missing model** (`assets/face_embedding.tflite` not in `filesDir` or assets)
  → `OperationResult.Error` with `ModelNotAvailableError` — never a crash, never
  a fabricated embedding.
- **Consumed** by both `FaceRegistrationViewModel` (5-angle enrolment) and
  `FaceRecognitionEngineImpl` (recognition).

### 3.4 Recognition (`recognize`) — status

`FaceRecognitionEngineImpl.recognize(snapshotPath)` is a **full production
implementation**:

1. Generates a query embedding via `FaceEmbeddingEngine`.
2. Scans the gallery via `EmbeddingMatcher.bestMatch()` (single-pass O(n),
   cosine similarity with `isUsable` / `isAboveThreshold` guards).
3. Above threshold → resolves `PersonEntity` → updates `highestConfidenceScore`
   if this match is stronger → returns `RecognizedPerson`.
4. Below threshold → persists `UnknownPersonEntity` (UNREVIEWED) → returns
   `UnknownPerson`.
5. Missing/corrupt rows are skipped per-row (wrong length, NaN/Inf, zero norm).

Threshold is injected via `@Named("faceMatchThreshold")` in `di/AiModule`.
Embeddings are never logged or exposed to the UI.

---

## 4. Memory Creation Flow

### 4.1 What exists today

Memory creation is **fully implemented** end-to-end:

| Concern | Status |
| ------- | ------ |
| Memory screen / route | Real UI — browse, search, detail, and creation from conversations |
| Persistence | `MemoryEntity` + `MemoryDao` + `MemoryRepository(Impl)` fully wired |
| Summarization / keywords / search | Gemma summarizer + keyword extractor + memory search engine all wired |
| Question logging | `QuestionLogEntity` + DAO/repo implemented, consumed by repeated-question detector |
| Home dashboard memories | Room-backed via `MemoryRepository.observeAll()` + `HomeMemoryMapper` |
| Conversation → Memory pipeline | `ConversationMemoryPipeline` (summarize → extract → build → persist) |
| Memory search UI | `MemorySearchScreen` with text/person/date filtering |

### 4.2 Data model (the pieces a memory is built from)

Room tables (schema v2) and their relationships:

```
people 1 ─ N memories          MemoryEntity(personId FK, CASCADE)
memories 1 ─ 0..N question_logs   QuestionLogEntity(matchedMemoryId FK, SET_NULL)
reminders                         (standalone table, no FK to memories)
```

| Entity               | Table            | Notes                                                          |
| -------------------- | ---------------- | -------------------------------------------------------------- |
| `MemoryEntity`       | `memories`       | `summary`, `keywords`, `dateTime`, `sourceType` (`CAMERA`/`CONVERSATION`/`MANUAL`/`IMPORTED`), `importanceScore`, `isPositiveMemory`, optional `personId` |
| `QuestionLogEntity`  | `question_logs`  | `queryText`, `queryKeywords`, optional `matchedMemoryId`, `repeatCount`, `lastAskedAt` |
| `ReminderEntity`     | `reminders`      | `title`, `reminderTime`, `repeatRule`, `status`, `patientResponse`, `addedByCaregiver` — independent of memories |

`MemoryDao` provides `insert/update/delete/observeAll/observeByPersonId/getById`;
`MemoryRepository` + `MemoryRepositoryImpl` delegate 1:1. All are DI-bound but
**no ViewModel injects them**.

### 4.3 Memory creation flow (implemented)

Two source types feed memory creation:

1. **From conversation** — `ConversationCaptureViewModel` →
   `ConversationArtifactDurabilityCoordinator` → `ConversationArtifactProcessor`
   → `ConversationMemoryProcessor` → `ConversationMemoryPipeline`:
   - `SummarizationEngine.summarize()` → `ConversationSummary`
   - `KeywordExtractionEngine.extractKeywords()` → keyword list
   - `MemoryBuilder.build()` → `Memory`
   - `MemoryMapper.toEntity()` → `MemoryEntity(sourceType = CONVERSATION)`
   - `MemoryRepository.insert()` → Room
2. **From camera** — recognized person's snapshot becomes a
   `MemoryEntity(sourceType = CAMERA)` (person-linked, via the recognition
   → capture → memory pipeline).

Keywords come from `KeywordExtractionEngine` (Task 4.2); question logs are
written through `QuestionLogRepository` (Task 4.6).

See `SEQUENCE_DIAGRAMS.md` §3 for the full interaction diagram.

---

## 5. Caregiver Synchronization Flow

### 5.1 What exists today

Sync has a **transport-independent domain layer** (`core/sync`) ready for any
backend. There is no network code, no Firebase, and no transport implementation
yet.

| Concern | Status |
| ------- | ------ |
| Sync domain | `SyncCoordinator`, `SyncPayloadBuilder`, `ConflictResolver`, `SyncStatusStore`, `SyncEngineImpl` — all pure-JVM testable |
| Sync payload | `SyncPayload` (people, embeddings, memories, unknown-people, reminders, timestamps) |
| Sync snapshot | `SyncSnapshot` (reads all repositories in a single consistent snapshot) |
| Sync transport | `SyncTransport` contract + `NoSyncTransportProvider` stub |
| Pairing storage | `PairConfigEntity` (`pair_configs`) + DAO/repo implemented; written locally by `CaregiverSetupScreen` (caregiver name + phone) |
| Caregiver approval | `PersonEntity.isApprovedByCaregiver: Boolean` (APPROVED/UNREVIEWED only; REJECTED deferred to Phase 8); `CaregiverStatus` enum on `UnknownPersonEntity` (UNREVIEWED/APPROVED/REJECTED) |
| Settings screen | Real UI — shows sync status, cache age, data counts; sync button present but no transport |
| Network deps | None |

### 5.2 Pairing concept (`PairConfigEntity`)

A **pair** is one row keyed by a shared `pairToken` linking a
`patientDeviceId` to a `caregiverDeviceId`, plus optional `caregiverName` /
`caregiverPhone` and `pairedAt`. `PairConfigDao.observeLatest()` returns the
most recent pair (`ORDER BY pairedAt DESC LIMIT 1`). `PairConfigRepository`
+ `PairConfigRepositoryImpl` delegate to the DAO; nothing consumes them yet.

`CaregiverStatus` (approval workflow) is tracked at the **person/unknown-person
level**, not on the pair row: `Person.approvalStatus` (UI sample data) and
`UnknownPersonEntity.caregiverStatus/caregiverLabel/caregiverRelationship`
(Room).

### 5.3 Intended (future) flow

The sync domain is implemented but requires a transport to become operational:

```
Settings screen (sync status) ──► SyncCoordinator.sync()
  ├─ SyncSnapshot.fromRepositories()          // consistent snapshot of all data
  ├─ SyncPayloadBuilder.build(snapshot)        // payload with timestamps
  ├─ SyncTransport.send(payload)               // requires a real transport impl
  │    └─ NoSyncTransportProvider              // stub: always returns error
  ├─ ConflictResolver.resolve(incoming, local) // field-level merge
  └─ SyncStatusStore.update(...)               // sync status persistence
```

A `SyncTransport` implementation (Firebase, P2P, etc.) is needed to make sync
operational. The settings screen already surfaces sync status and data counts.
Pairing UI would live in `feature/settings` and write through
`PairConfigRepository`.

**Blocked on:** a sync transport implementation, pairing UI.

---

## 6. Navigation Map

All routes are `@Serializable` types in `navigation/NavRoutes.kt`, wired in
`navigation/AppNavHost.kt` (start destination: `SplashRoute`).

| Route                            | Args              | Feature file                     | Purpose                          |
| -------------------------------- | ----------------- | -------------------------------- | -------------------------------- |
| `SplashRoute`                    | —                 | `feature/splash`                 | Splash → Home after 2 s          |
| `OnboardingRoute`                | —                 | `feature/onboarding`             | First-launch onboarding (5 steps) |
| `HomeRoute`                      | —                 | `feature/home`                   | Patient dashboard (Room-backed)  |
| `PeopleRoute`                    | —                 | `feature/people`                 | People list (Room + face count)  |
| `PersonDetailRoute`              | `personId`        | `feature/people`                 | Person detail + capture entry    |
| `RegisterPersonRoute`            | —                 | `feature/people`                 | Add person form                  |
| `EditPersonRoute`                | `personId`        | `feature/people`                 | Edit person form                 |
| `FaceRegistrationWizardRoute`    | `personId`,`personName` | `feature/faceRegistration` | 5-angle capture wizard       |
| `CameraRoute`                    | `personId?`,`captureAngle?` | `feature/camera` | Live preview + capture + detection |
| `ConversationRoute`              | —                 | `feature/conversation`           | Conversation (real-time STT + memory pipeline) |
| `MemoryRoute`                    | —                 | `feature/memory`                 | Memory search + browse + detail  |
| `RemindersRoute`                 | —                 | `feature/reminders`              | Patient reminders (real UI + scheduling) |
| `EmergencyRoute`                 | —                 | `feature/emergency`              | Emergency contact + caregiver dialer     |
| `SettingsRoute`                  | —                 | `feature/settings`               | Settings + sync status           |

Home quick actions are split into two sections: a **"Quick Start"** section
at the top (visible without scrolling) with "Who Is This?" → `RecognitionRoute`
and "Start Conversation" → `ConversationRoute`, and a **"Quick actions"** grid
below with How It Works, Family & Friends, Search Memory, Reminders, Emergency,
Settings, and Review Unknown People.

---

## 7. Maturity Summary

| Flow                            | Implemented                                                      | Gap                                                          |
| ------------------------------- | ---------------------------------------------------------------- | ------------------------------------------------------------ |
| **Patient conversation**        | Full UI (start/pause/resume/stop) + Vosk STT + Gemma summarizer + durable artifact processing → Room (memory + reminder) | Background processing, conversation history browsing |
| **Face recognition**            | Live ML Kit detection; 5-angle capture + FaceNet embedding; `FaceRecognitionEngineImpl` + `EmbeddingMatcher`; score persistence; UnknownPerson flow | On-device verification, vector index for large galleries |
| **Memory creation**             | Full pipeline (conversation → summarize → extract → build → Room); search UI with text/person/date filtering; Home dashboard reads Room | Memory editing, memory deletion, import/export |
| **Reminders**                   | Write path (conversation → `DeterministicReminderEngine` → Room); read path (Home card + `RemindersScreen`); scheduling via `AlarmManager` + `BOOT_COMPLETED`; notifications via `ReminderNotificationManager` | Recurring reminders, patient history |
| **Emergency**                   | Caregiver contact display, system dialer integration, safety guidance steps | Additional emergency services, GPS location sharing |
| **Caregiver synchronization**   | Transport-independent sync domain (`SyncCoordinator`, `SyncPayloadBuilder`, `ConflictResolver`, `SyncStatusStore`); settings screen shows sync status | Transport implementation (Firebase/P2P), pairing UI |

See `SEQUENCE_DIAGRAMS.md` for step-by-step interaction diagrams of each flow
(both current and intended), and `MODULE_DEPENDENCIES.md` for the module-level
dependency graph.
