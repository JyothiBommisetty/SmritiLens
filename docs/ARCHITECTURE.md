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
- **`core/ai/contracts`** — 7 engine interfaces (`FaceRecognitionEngine`,
  `SpeechRecognitionEngine`, `SummarizationEngine`, `KeywordExtractionEngine`,
  `MemorySearchEngine`, `ReminderEngine`, `SyncEngine`). All methods are
  `suspend` and return `OperationResult<T>`.
- **`core/ai/impl`** — real engine implementations (Task 2.4–3.1):
  `TFLiteFaceEmbeddingEngine`, `VoskSpeechRecognitionEngine`,
  `GemmaSummarizationEngine`, plus their loaders and helpers.
- **`core/ai/placeholder`** — engines that compile but always throw
  `UnsupportedOperationException`; they exist so features can wire contracts
  before a real engine lands.
- **`di/AiModule`, `di/CameraModule`, `di/DatabaseModule`** — Hilt bindings
  that swap implementations behind the contracts.

### 1.3 Tech stack (relevant to these flows)

| Concern          | Choice                                                          |
| ---------------- | --------------------------------------------------------------- |
| UI / Navigation  | Jetpack Compose (Material 3) · Navigation Compose type-safe routes |
| DI               | Hilt 2.59.2 + KSP 2.3.6                                         |
| Persistence      | Room 2.8.4 (`memory_assistant.db`, schema version 2)             |
| Camera           | CameraX 1.6.1 (`Preview` + `ImageAnalysis` + `ImageCapture`)     |
| Face detection   | ML Kit face-detection 16.1.7 (real-time, in `feature/camera`)    |
| Face embedding   | TensorFlow Lite 2.16.1 (FaceNet, `core/ai/impl`)                 |
| Speech-to-text   | Vosk 0.3.75 (on-device, `core/ai/impl`)                          |
| Local LLM        | MediaPipe tasks-genai 0.10.27 (Gemma, `core/ai/impl`)            |
| Sync             | None yet — `SyncEngine` is contract-only (no network/Firebase)   |

---

## 2. Patient Conversation Flow

### 2.1 What exists today

The conversation feature is a **navigable placeholder**. It does **not** yet
perform speech recognition, summarization, or persistence.

| Concern | Status |
| ------- | ------ |
| Route & navigation | Implemented (`ConversationRoute`, reachable from Home) |
| Screen | Placeholder — static `Text("Conversation Screen")` |
| Speech recognition | Contract (`SpeechRecognitionEngine`) + real Vosk engine implemented, **not wired to UI** |
| Summarization | Contract (`SummarizationEngine`) + real Gemma engine implemented, **not wired to UI** |
| Transcript/memory persistence | Not connected (no repository/Room in this flow) |

### 2.2 Flow steps

1. **Splash** → auto-navigates to **Home** (`SplashViewModel` delays
   `Constants.SPLASH_DURATION_MS`, then `SplashUiState.NavigateToHome`).
2. On Home, the **"Start Conversation"** quick action
   (`HomeScreen.kt`) invokes `onNavigateToConversation`.
3. `AppNavHost` maps that callback to
   `navController.navigate(ConversationRoute)`.
4. `conversationDestination` composes `ConversationScreen(onBack)`.
5. The screen renders `AppScaffold(title = "Conversation")` with a centered
   static label; the back arrow pops back to Home.

### 2.3 Intended (future) flow

The architecture is ready for the real flow. The sequence below is what the
wiring is designed to support (see `SEQUENCE_DIAGRAMS.md` §1):

```
ConversationViewModel
  └─ onSpeechResult(audioFile)
       ├─ SpeechRecognitionEngine.recognizeSpeech(audioFile)   → SpeechTranscript
       └─ SummarizationEngine.summarize(transcript)            → ConversationSummary
            └─ MemoryRepository.insert(MemoryEntity(sourceType = CONVERSATION))
```

Key building blocks already in place:

- `SpeechRecognitionEngine.recognizeSpeech(audioFilePath)` →
  `OperationResult<SpeechTranscript>` (`text`, `confidence`, `isFinal`).
- `SummarizationEngine.summarize(transcript)` →
  `OperationResult<ConversationSummary>` (`summary`, `keyPoints`, `keywords`).
- `VoskSpeechRecognitionEngine` and `GemmaSummarizationEngine` are bound in
  `di/AiModule` and production-ready; models are optional assets and a missing
  model returns a typed `ModelNotAvailableError`.
- `MemoryEntity.sourceType` already includes `CONVERSATION`.

**Blocked on:** audio capture, wiring the engines into
`ConversationViewModel`, and a submit path that writes the summarized memory.

---

## 3. Face Recognition Flow

### 3.1 What exists today

Face recognition spans three sub-capabilities at different maturity levels:

| Capability                            | Status                                                        |
| ------------------------------------- | ------------------------------------------------------------- |
| **Face detection** (live, in-frame)   | ✅ Implemented + wired (`MLKitFaceDetectionEngine`)           |
| **Face capture** (photo per angle)    | ✅ Implemented + wired (`CameraViewModel` → Room + disk)      |
| **Face embedding** (FaceNet pipeline) | ✅ Implemented, **not yet consumed** (`TFLiteFaceEmbeddingEngine`) |
| **Face recognition** (`recognize`)    | ⛔ Contract + placeholder only (`PlaceholderFaceRecognitionEngine`) |
| **Embedding persistence**             | ⛔ DAO/repo present, **not consumed**                          |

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

### 3.3 FaceNet embedding pipeline (implemented, unconsumed)

```
FaceEmbeddingEngine.generateEmbedding(snapshotPath)
  └─ TFLiteFaceEmbeddingEngine        (@Singleton, Dispatchers.Default)
      └─ FaceEmbeddingGenerator
          ├─ FaceModelLoader.interpreterOrNull()   // assets/face_embedding.tflite
          ├─ FacePreprocessor.preprocess(path)     // [1,160,160,3] float, RGB ∈ [-1,1]
          └─ interpreter.run(..., FloatArray(512))
      └─ FaceEmbeddingResult(snapshotPath, embedding[512], modelName, dimension, generatedAt)
```

- **Input** `[1, 160, 160, 3]` float (center-cropped 160×160, `[-1, 1]`).
- **Output** `[1, 512]` float (the face embedding).
- **Missing model** (`assets/face_embedding.tflite` not bundled) →
  `OperationResult.Error` with `ModelNotAvailableError` — never a crash, never
  a fabricated embedding.
- **Not wired** — nothing calls `generateEmbedding()` yet; `FaceEmbeddingDao`
  / `FaceEmbeddingRepository` are bound in DI but have no consumers.

### 3.4 Recognition (`recognize`) — status

`FaceRecognitionEngine.recognize(snapshotPath)` is **contract-only**. The only
implementation (`PlaceholderFaceRecognitionEngine`) throws
`UnsupportedOperationException`. It is not bound in `di/AiModule`, so it cannot
even be injected. Recognition (matching a snapshot's embedding against stored
`face_embeddings` + `people`) is the next milestone.

---

## 4. Memory Creation Flow

### 4.1 What exists today

**There is no memory "creation" flow yet.** The persistence layer and AI engine
contracts are complete, but the feature layer is a placeholder:

| Concern | Status |
| ------- | ------ |
| Memory screen / route | Placeholder (`MemoryRoute`, "Search Memory" quick action) |
| Create / submit UI | Not implemented (`MemoryViewModel` is empty) |
| Persistence | `MemoryEntity` + `MemoryDao` + `MemoryRepository(Impl)` fully implemented, **unconsumed** |
| Summarization / keywords / search | Engines exist (Gemma impl for summarization); **not wired to memory** |
| Question logging | `QuestionLogEntity` + DAO/repo implemented, **unconsumed** |
| Home dashboard memories | Hard-coded `SAMPLE_TODAYS_MEMORIES` (not from Room) |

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

### 4.3 Intended (future) creation flow

Two source types are designed to feed memory creation (see
`SEQUENCE_DIAGRAMS.md` §3):

1. **From conversation** — a transcript is summarized
   (`SummarizationEngine.summarize`) into `ConversationSummary` and persisted as
   a `MemoryEntity(sourceType = CONVERSATION)`.
2. **From camera** — a recognized person's snapshot becomes a
   `MemoryEntity(sourceType = CAMERA)` (person-linked).

In both cases keywords come from `KeywordExtractionEngine` (contract exists;
not yet bound) and question logs would be written through
`QuestionLogRepository`.

**Blocked on:** the memory feature UI/form, wiring the AI engines into a
`MemoryViewModel`, and the conversation→memory submit path.

---

## 5. Caregiver Synchronization Flow

### 5.1 What exists today

**Sync is abstraction-only.** There is no network code, no Firebase, no
Retrofit/OkHttp dependency, and no `SyncEngine` implementation.

| Concern | Status |
| ------- | ------ |
| Sync engine | Contract only: `SyncEngine.sync(patientDeviceId, caregiverDeviceId)` |
| Sync result model | `SyncResult(lastSyncedAt, itemsSynced, conflictsResolved)` |
| Pairing storage | `PairConfigEntity` (`pair_configs`) + DAO/repo implemented, **unconsumed** |
| Caregiver approval | `CaregiverStatus` enum (`UNREVIEWED/APPROVED/REJECTED`) on `Person` (UI) + `UnknownPersonEntity` |
| Q&A log for sync | `QuestionLogEntity` + DAO/repo implemented, **unconsumed** |
| Settings screen | Placeholder (`Text("Settings Screen")`) |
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

The intended sync flow (see `SEQUENCE_DIAGRAMS.md` §4) is:

```
Pairing:  Settings → create pair (patient ↔ caregiver) → PairConfigRepository.insert
Syncing:  SyncEngine.sync(patientDeviceId, caregiverDeviceId)
            ├─ upload new memories / question logs / captures
            ├─ pull caregiver-approved labels & reminders
            └─ return SyncResult(lastSyncedAt, itemsSynced, conflictsResolved)
```

A `SyncEngineImpl` would be bound in `di/AiModule` behind the `SyncEngine`
contract; pairing UI would live in `feature/settings` and write through
`PairConfigRepository`.

**Blocked on:** a sync backend or P2P transport, `SyncEngine` implementation,
and the settings/pairing UI.

---

## 6. Navigation Map

All routes are `@Serializable` types in `navigation/NavRoutes.kt`, wired in
`navigation/AppNavHost.kt` (start destination: `SplashRoute`).

| Route                            | Args              | Feature file                     | Purpose                          |
| -------------------------------- | ----------------- | -------------------------------- | -------------------------------- |
| `SplashRoute`                    | —                 | `feature/splash`                 | Splash → Home after 2 s          |
| `OnboardingRoute`                | —                 | `feature/onboarding`             | Onboarding (placeholder)        |
| `HomeRoute`                      | —                 | `feature/home`                   | Patient dashboard                |
| `PeopleRoute`                    | —                 | `feature/people`                 | People list                      |
| `PersonDetailRoute`              | `personId`        | `feature/people`                 | Person detail + capture entry    |
| `RegisterPersonRoute`            | —                 | `feature/people`                 | Add person form                  |
| `EditPersonRoute`                | `personId`        | `feature/people`                 | Edit person form                 |
| `FaceRegistrationWizardRoute`    | `personId`,`personName` | `feature/faceRegistration` | 5-angle capture wizard       |
| `CameraRoute`                    | `personId?`,`captureAngle?` | `feature/camera` | Live preview + capture + detection |
| `ConversationRoute`              | —                 | `feature/conversation`           | Conversation (placeholder)       |
| `MemoryRoute`                    | —                 | `feature/memory`                 | Memory (placeholder)             |
| `RemindersRoute`                 | —                 | `feature/reminders`              | Reminders (placeholder)          |
| `EmergencyRoute`                 | —                 | `feature/emergency`              | Emergency (placeholder)          |
| `SettingsRoute`                  | —                 | `feature/settings`               | Settings (placeholder)           |

Home quick actions map as: "Who Is This?" → `CameraRoute()`,
"Start Conversation" → `ConversationRoute`, "Search Memory" → `MemoryRoute`,
"Emergency" → `EmergencyRoute`; top-bar icons/actions reach People, Reminders,
Onboarding, and Settings.

---

## 7. Maturity Summary

| Flow                            | Implemented                                                      | Gap                                                          |
| ------------------------------- | ---------------------------------------------------------------- | ------------------------------------------------------------ |
| **Patient conversation**        | Navigation + Vosk STT engine + Gemma summarizer (engine-only)    | Audio capture; wiring engines into UI; memory persistence     |
| **Face recognition**            | Live ML Kit detection; 5-angle capture to disk + Room; FaceNet embedding pipeline (engine-only) | Consuming embeddings; `recognize` impl + matching; embedding persistence |
| **Memory creation**             | Full data layer (`memories`, `question_logs`); Gemma summarizer (engine-only) | Memory feature UI; wiring summarization/keywords/search; create+submit |
| **Caregiver synchronization**   | Sync contract + `SyncResult`; pairing schema (`pair_configs`); approval status | `SyncEngine` impl + backend/P2P; pairing & settings UI |

See `SEQUENCE_DIAGRAMS.md` for step-by-step interaction diagrams of each flow
(both current and intended), and `MODULE_DEPENDENCIES.md` for the module-level
dependency graph.
