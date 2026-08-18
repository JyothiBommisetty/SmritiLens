# SmritiLens (RElens) — Project Audit

> **Audit type:** Current state only — this revision was refreshed after the stabilization pass (see Appendix); no new feature work is proposed here.
> **Scope:** All statements are based on the current source of the `app` module. HEAD is `be9fccb` (Task 8.9 — OnboardingViewModel error handling). Items within 5.1 are called out as incomplete explicitly; **no planned feature is described as implemented unless it exists in code today.**
> **Build status (verified `.\gradlew.bat :app:assembleDebug`):** **GREEN.** `assembleDebug`, `testDebugUnitTest` (608 tests, 0 failures, 0 errors), `compileDebugAndroidTestKotlin` and `lintDebug` (0 errors, version-update notices only) all pass.
> **Repository:** single-module Android app `app/` (namespace `com.smritilens.re_lens`).

---

## 1. Executive Summary

SmritiLens is a single-module Compose app intended to help a person with memory
loss recognize people, replay positive moments, and stay connected to a
caregiver, using **on-device AI** (face recognition, speech-to-text,
summarization).

Since the previous audit the **core enrolment slice is now real and
Room-backed**: people CRUD, the 5-angle face-registration wizard, and the camera
capture → validate → dedupe → embedding → persist pipeline all flow through
`domain/repository` into the Room database, a **real `FaceRecognitionEngine`
implementation plus a "Who Is This?" recognition screen** have been added, the
**conversation feature is fully implemented** with real-time STT, durable
artifact processing, and automatic memory + reminder creation, the **memory
search/browse/detail** screens are real UI, and **onboarding** is a 5-step flow.

The tree now **compiles**, every implemented feature is reachable through
navigation, and the recognition feature is fully wired. Remaining gaps are
capability gaps, not build/reachability gaps:

- **2 of the 15 destinations are still placeholder stubs**
  (`Text(text = "... Screen")`) — Reminders and Emergency only.
- **Home's memory sections now read real Room data** (`positiveMemory` and
  `todaysMemories` come from `MemoryRepository.observeAll()` via the Task 5.1
  `HomeMemoryMapper`); the **next-reminder card also reads real reminders**
  (`ReminderRepository.observeAll()` via `HomeReminderMapper`, Task 5.4), and
  since Task 5.11 the `reminders` table is **written** too — the conversation
  durability worker derives a deterministic reminder from the transcript of
  every successfully saved conversation and persists it through
  `ReminderRepository` (best-effort, at-least-once aware).
- **Vosk (STT) now runs a real conversation flow that is summarized and
  keyword-extracted, but nothing is persisted.** Task 3.3 added
  `feature/conversation/session` — a `ConversationSession` wiring the Task 3.1
  recorder to the Task 3.2 streaming `core/speech` engine
  (`recognize(Flow<PCMChunk>)` → partial/final transcripts) with a
  live-transcript capture screen. Task 3.4 adds `core/conversation/` — a
  `ConversationBuilder` that turns each ended session into an immutable
  `ConversationArtifact` (full transcript + partial history + timing +
  metadata), emitted by `ConversationController.artifacts`. Task 4.1 adds
  `core/memory/` — a `GemmaSummarizationEngine` (MediaPipe `LlmInference`) that
  summarizes the artifact into an immutable `ConversationSummary` (title,
  summary, bulletPoints, generatedAt, processingTimeMillis, modelVersion),
  typed `SummarizationResult` / `SummarizationException`, off the main thread.
  Task 4.2 adds a deterministic `RuleBasedKeywordExtractionEngine` (no LLM) that
  turns the summary into a structured `KeywordExtractionResult` — flat keyword
  index + typed people/places/dates/times/actions/topics. Task 4.3 adds the
  domain-level `MemoryBuilder` (`core/memory/builder/`) that combines the
  summary + keywords + optional metadata into an immutable `MemoryDraft`
  (memoryId, personId, title, summary, keywords, dateTime, location,
  importanceScore, sourceType, isPendingReview, isPositiveMemory) with DI'd ID
  generation and typed `MemoryBuildResult`/`MemoryBuildException`. **Task 4.4
  adds the persistence boundary**: `data/mapper/MemoryMapper` converts the
  draft to/from the `MemoryEntity` field-for-field (every column-preserved
  field survives; `title` has no Room column and is documented, not silently
  dropped), and the existing `MemoryRepository`/`MemoryRepositoryImpl`/`MemoryDao`
  write it to `memories`. **Task 4.5 adds the search side**:
  `core/memory/search/` — a deterministic `MemorySearchEngine`/`MemorySearchEngineImpl`
  over the *existing* `MemoryRepository` (text/keywords/person/date filters,
  typed `MemorySearchException`, linear weighted ranking, 19 pure-JVM tests).
  **Task 4.6 adds the repeated-question side**: `core/memory/question/` — a
  `RepeatedQuestionDetector`/`RepeatedQuestionDetectorImpl` that compares a new
  question (`queryText`, `currentTime`, configurable window/threshold) against
  *existing* `QuestionLogRepository` logs via deterministic token Jaccard
  normalization (`QuestionNormalization`, typed `RepeatedQuestionException`),
  never the DAO, read-only (24 pure-JVM tests).
  **Task 4.7 adds the conversation → memory orchestration**:
  `core/memory/pipeline/` — `ConversationMemoryPipeline`/`ConversationMemoryPipelineImpl`
  (`suspend fun process(artifact, metadata)`), turning a completed
  `ConversationArtifact` into a persisted memory by invoking the existing
  summarize → extract → build → `MemoryMapper` → `MemoryRepository.insert`
  chain in a fixed order, folding every stage failure into a typed
  `ConversationMemoryPipelineException`
  (`SUMMARIZATION`/`KEYWORD_EXTRACTION`/`MEMORY_BUILD`/`PERSISTENCE`) that
  preserves the original `cause`, and propagating cancellation unchanged
  (22 pure-JVM tests).
  **Task 5.1 closes the consumer gap**: `ConversationCaptureViewModel`
  collects `ConversationController.artifacts` and pushes each completed
  conversation through a thin patient-safe `ConversationMemoryProcessor`
  (`feature/conversation/session`) into the existing
  `ConversationMemoryPipeline` (default `MemoryBuildMetadata()` → unresolved
  person → `isPendingReview = true`), surfacing `"Saving memory..."` /
  `"Memory saved"` / stage-safe failures as snackbars on the existing
  `SnackbarHost`; `HomeViewModel` observes `MemoryRepository.observeAll()`
  (combined with the 60 s clock) and maps entities to dashboard items through
  the pure `HomeMemoryMapper` (title derived from summary; `Today`/`Yesterday`/
  `MMMM d`; today-filtered newest-first; newest positive-memory selection).
  Search + repeated detection remain bound but
  unconsumed by any feature.
  `SyncEngine` is contract-only (no impl, no Dagger binding); the
  legacy `core/ai/contracts/ReminderEngine` stays a contract-only shell,
  shadowed by the real `core/memory/reminder/ReminderEngine` (Task 5.11,
  bound in `MemoryModule`) — the same shadow pattern as the
  `Summarization`/`KeywordExtraction`/`MemorySearch` contracts; the legacy
  `core/ai/contracts/MemorySearchEngine` stays contract-only.
- **Orphaned image files** are not cleaned on person deletion / wizard retake /
  recognition snapshots; a `FileStorageManager` abstraction now exists as the
  single future owner of the file lifecycle but has **not yet been migrated**
  into the features.
- **Tests are concentrated in the AI/conversation/memory cores + the first
  Room instrumentation.** 313 pure-JVM
  unit tests cover the vision core (FaceNet embedding, cosine similarity,
  recognition engine), the speech core (Task 3.2 streaming engine), the
  conversation session (Task 3.3 lifecycle/assembly), the conversation artifact
  (Task 3.4 builder), the conversation controller, the summarization engine
  (Task 4.1), the keyword extraction engine (Task 4.2), the memory builder
  (Task 4.3), the memory search engine (Task 4.5, 19 tests), the repeated
  question detector (Task 4.6, 24 tests), the conversation memory pipeline
  (Task 4.7, 22 tests), the conversation memory processor (Task 5.1, 10 tests),
  the home memory mapper (Task 5.1, 10 tests), the reminder extraction engine
  (Task 5.11, 19 tests), the reminder mapper (Task 5.11, 4 tests) and the Task
  5.8 durability worker's reminder integration (Task 5.11, 6 tests); the Task 4.4
  in-memory-Room instrumented
  test (`MemoryRepositoryInstrumentedTest`, 14 scenarios incl. the 13 required —
  insert/retrieve/update/delete/observe + field-preservation round-trips +
  FK-failure + empty DB) covers `MemoryDraft → MemoryMapper → MemoryRepositoryImpl
  → MemoryDao → Room`. No UI tests yet.

**Top 3 risks:**
1. **Orphaned AI + data** — `question_logs` and `pair_configs` (2 of 8
   tables) are still unreachable from any screen, and the Task 4.5 search +
   Task 4.6 repeated-question engines are bound but unconsumed;
   `memories` is live (written by the conversation flow, read by Home) and
   `reminders` is now live on both sides too (written by the conversation
   durability worker since Task 5.11, read by Home).
2. **Unimplemented product flows** — memory management/search UI, caregiver/sync,
   and the caregiver review of unknown people are absent.
   Conversation → memory is wired end-to-end, Home reads real memories
   and real reminders (Tasks 5.1/5.4), and the conversation flow writes
   reminders (Task 5.11).
3. **Security posture** — `allowBackup="true"` with an **empty** backup-rule
   set (no exclusions) backs up face photos, embeddings, unknown-person
   snapshots and the plaintext DB; there is no `INTERNET` permission, which is
   the one mitigating factor.

---

## 2. Folder Structure

Single-module `app` with a conventional Clean Architecture layout.

| Directory | Responsibility | Notes |
| --------- | -------------- | ----- |
| `<root>` / `MainActivity.kt`, `MemoryAssistantApp.kt`, `MemoryAssistantApplication.kt` | Edge-to-edge app entry, theme, NavHost, `@HiltAndroidApp` | Minimal; Splash is start destination |
| `navigation/` | `AppNavHost`, `NavRoutes` (type-safe `@Serializable` routes) | All 15 feature routes registered |
| `feature/splash` | Splash → Home after 2 s (`Constants.SPLASH_DURATION_MS`) | Real timer state machine |
| `feature/onboarding` | Onboarding | **Placeholder** (stub) |
| `feature/home` | Dashboard, clock loop, `HomeMemoryMapper` (Task 5.1), `HomeReminderMapper` (Task 5.4) | UI real; memory sections Room-backed via `MemoryRepository.observeAll()` (Task 5.1); next-reminder card Room-backed via `ReminderRepository.observeAll()` (Task 5.4); Reminders/Settings/Onboarding have no on-screen entry |
| `feature/people` | People list / detail / register / edit / delete | **Room-backed** — reachable from Home "Family & Friends" |
| `feature/faceRegistration` | 5-angle wizard state machine | **Real + DB-derived completion**, resume, retake |
| `feature/camera` | CameraX preview, ML Kit detection (`feature/camera/analyzer`), validation, capture, embedding persist | **Most complete feature** |
| `feature/recognition` | "Who Is This?" camera + recognition screen | **Real, compiles, reachable** from Home |
| `feature/conversation` | Conversation capture & UI | Audio capture (Task 3.1): `feature/conversation/audio/` — `AudioRecorder` + `AudioRecorderImpl` (AudioRecord, focus, off-thread PCM stream), typed `AudioCaptureException`, `AudioCaptureViewModel`, `AudioCaptureScreen`. **Conversation session (Task 3.3)**: `feature/conversation/session/` — `ConversationSession` + `ConversationSessionImpl` (recorder ⇄ recognizer coordination, `ConversationState`, `ConversationEvent`, `ConversationException`, `ConversationController` + `TranscriptAssembler`) and the real `ConversationCaptureScreen` (state, elapsed, live transcript; no summary/keywords). **Conversation artifact (Task 3.4)**: the controller finalizes each ended session into a `ConversationArtifact` (`core/conversation`) and submits it to the Task 5.8 durability coordinator; stubs removed. **Conversation → memory (Task 5.1)**: the artifact is run through `ConversationMemoryProcessor` → `ConversationMemoryPipeline` → Room, with snackbar-only `"Saving memory..."` / `"Memory saved"` / stage-safe messages on the existing `SnackbarHost`. **Durable processing (Task 5.8)**: `feature/conversation/durability/` — `ConversationArtifactDurabilityStore`/`FileConversationArtifactDurabilityStore` (JSON staging in `filesDir/conversation_artifact_staging`, temp-file + rename writes, malformed files skipped) and `ConversationArtifactDurabilityCoordinator`/`ConversationArtifactProcessor` (app-lived worker started in `MemoryAssistantApplication.onCreate`, startup replay of anything still staged, in-process dedup by `conversationId`, bounded retry, staged copy deleted only after the pinned `"Memory saved"` success string). The controller submits every finalized artifact to the coordinator (its `artifacts` flow is gone) and `ConversationCaptureViewModel` observes the coordinator's `status` side channel (see `docs/conversation_artifact_durability.md`) |
| `feature/memory` | Memory search & UI | **Placeholder** (stub) |
| `feature/reminders` | Reminders UI | **Placeholder** (stub) |
| `feature/emergency` | Emergency UI | **Placeholder** (stub) |
| `feature/settings` | Settings/pairing UI | **Placeholder** (stub) |
| `core/ai/contracts` | `FaceEmbeddingEngine`, `FaceRecognitionEngine`, `SpeechRecognitionEngine`, `SummarizationEngine`, `KeywordExtractionEngine`, `MemorySearchEngine`, `ReminderEngine`, `SyncEngine` | Contracts only |
| `core/ai/impl` | Real TFLite / Vosk / Gemma / FaceNet-recognition pipelines + model loaders | Real; STT/LLM **unconsumed** |
| `core/vision` | `FaceDetectionEngine` + `MLKitFaceDetectionEngine`; `FaceCropper` + `FaceCropperImpl` + `FaceCropException`; `FaceEmbeddingEngine` + `TFLiteFaceEmbeddingEngine` + `FaceModelLoader` + `FaceEmbeddingException`; `EmbeddingComparator` + `CosineSimilarityComparator` + `EmbeddingComparisonException`; `RecognitionEngine` + `RecognitionEngineImpl` + `RecognitionException`; `model/` (`DetectedFace`, `BoundingBox`, `FaceLandmarks`, `HeadPose`, `AlignedFaceImage`, `FaceCropResult`, `FaceEmbedding`, `FaceEmbeddingResult`, `EmbeddingComparisonResult`, `RecognitionCandidate`, `RecognitionResult`, `RecognitionResultKind`) | ML Kit isolated; aligned-face FaceNet embedding (2.4); cosine-similarity comparison (2.5); recognition engine coordinating components via repositories only (2.6); no Room/UI knowledge |
| `core/audio` | Shared audio contract: `PCMChunk`, `AudioConfiguration` (16 kHz / mono / PCM-16) | Consumed by the Task 3.1 recorder (`feature/conversation/audio`) and the Task 3.2 recognizer (`core/speech`) |
| `core/speech` | Streaming speech-to-text: `SpeechRecognitionEngine` + `VoskSpeechRecognitionEngine`, `SpeechModelLoader` + `SpeechModelSource`, `SpeechTranscript`, `SpeechRecognitionResult` (`Partial`/`Final`/`Error`), `SpeechRecognitionException` (typed) | Vosk-backed; consumes `Flow<PCMChunk>` from `core/audio`; loaded model reused, sessions serialized, off-main-thread; **consumed** by the Task 3.3 `ConversationSession` |
| `core/conversation` | Conversation artifact: `ConversationArtifact` (immutable; id, start/end time, duration, `fullTranscript`, `partialTranscriptHistory`, language, metadata), `ConversationBuilder` (partials → history, finals → transcript, `finish()` returns the artifact), `ConversationLanguage`, `ConversationMetadata`, `ConversationArtifactException` (typed) | Pure text assembly — no summarization/keywords/persistence; **consumed** by the Task 3.4 `ConversationController`, which submits every finished artifact to the Task 5.8 durability coordinator |
| `core/memory` | Summarization (Task 4.1): `SummarizationEngine` (accepts `ConversationArtifact`), `GemmaSummarizationEngine` (MediaPipe `LlmInference`, off-main, prompt + escaped-string JSON parse, clock seam), `SummaryModelLoader` + `SummaryModelSource` (loads the `.gguf` once, typed `MODEL_NOT_AVAILABLE`/`MODEL_LOAD_FAILURE`), `ConversationSummary` (immutable: title, summary, bulletPoints, generatedAt, processingTimeMillis, modelVersion), `SummarizationResult` (Success/Failure), `SummarizationException` (typed). Keyword extraction (Task 4.2): `KeywordExtractionEngine` (accepts `ConversationSummary`), `RuleBasedKeywordExtractionEngine` (deterministic regex + lexicons, no LLM), `KeywordExtractionResult` (flat `keywords` index + people/places/dates/times/actions/topics + `processingTimeMillis`), `ExtractedEntity`/`ExtractedKeyword`/`ExtractedEntityType` (PERSON/PLACE/DATE/TIME/ACTION/TOPIC/UNKNOWN), `KeywordExtractionException` (typed `INVALID_INPUT`). Memory builder (Task 4.3): `core/memory/builder/` — `MemoryBuilder` (accepts `ConversationSummary` + `KeywordExtractionResult`), `MemoryBuilderImpl` (deterministic, validation: source/title/summary/person/score, pins `SourceType.CONVERSATION`, default importance `0.5f`, pending review from person id), `MemoryDraft` (mirrors the `memories` table: memoryId, personId, title, summary, keywords, dateTime, location, importanceScore, sourceType, isPendingReview, isPositiveMemory), `MemoryBuildResult` (Success/Failure), `MemoryBuildException` (typed), `MemoryIdGenerator` + `UuidMemoryIdGenerator` (DI seam). Memory search (Task 4.5): `core/memory/search/` — `MemorySearchEngine`/`MemorySearchEngineImpl` (deterministic search over the *existing* `MemoryRepository`), `MemorySearchQuery` (text/person/startDate/endDate/keywords/limit, all optional, AND-combined), `MemorySearchResult` + `MemoryMatchReason` (KEY/PERSON/SUMMARY/PARTIAL_KEYWORD/DATE/UNRESTRICTED), `MemorySearchException` (typed `InvalidDateRange`/`InvalidLimit`). Repeated-question detection (Task 4.6): `core/memory/question/` — `RepeatedQuestionDetector`/`RepeatedQuestionDetectorImpl` (read-only; queries the existing `QuestionLogRepository` only, never the DAO; deterministic token Jaccard; tie-break score → newest timestamp → ascending questionId), `QuestionNormalization` (pure text pipeline, no LLM), `RepeatedQuestionResult`, `RepeatedQuestionException` (typed `EmptyQuery`/`InvalidWindow`/`InvalidThreshold`); defaults: 10-minute window, 0.5 inclusive threshold, `repeatCount` read from the matched `QuestionLogEntity.repeatCount` | Domain-driven home of the memory pipeline; **no persistence here** — engines + builder + search bound in `di/MemoryModule`. Conversation→memory orchestration (Task 4.7): `core/memory/pipeline/` — `ConversationMemoryPipeline`/`ConversationMemoryPipelineImpl` (`suspend process(artifact, metadata)`; summarize → extract → build → `MemoryMapper.toEntity()` → `MemoryRepository.insert()`; per-stage typed `ConversationMemoryPipelineException`, cancellation preserved), bound in `di/MemoryModule`, **unconsumed** by any screen; drafts cross into Room only through the Task 4.4 mapper/repository |
| `core/storage` | `FileStorageManager` — single owner of user-media file lifecycle | New abstraction; **not yet migrated** into features |
| `core/ai/models`, `core/ai/exceptions` | AI result/error DTOs | Typed error hierarchy |
| `core/common` | `OperationResult`, `Constants` | Utility |
| `core/model` | Shared enums: `CaptureAngle`, `SourceType`, `ReminderStatus`, `CaregiverStatus`, `PatientResponse`, `RepeatRule` | — |
| `core/ui/components` | `AppScaffold`, buttons, cards, `LoadingIndicator`, `EmptyState`, dialogs | Design system |
| `core/ui/theme` | Color, Type, Spacing, Elevation, Corner, Size, Animation, Accessibility, `TypographyExtensions` | Design system |
| `data/local/entity` | 8 Room entities + `PersonWithFaceCount` projection | v2 |
| `data/local/dao` | 8 DAOs | — |
| `data/local/converter` | `FloatArrayConverter`, `LocalDateTimeConverter`, `StringListConverter` | — |
| `data/mapper` | `MemoryMapper` — the `MemoryDraft` ↔ `MemoryEntity` boundary converter (Task 4.4) | Field-for-field; `title` has no Room column (documented, not silently dropped) |
| `data/local/database` | `MemoryAssistantDatabase` (v2) | `memory_assistant.db` |
| `data/local/storage` | `FileStorageManagerImpl` (`@Singleton`) | Backs `core/storage` abstraction |
| `data/repository` | 8 repository impls | — |
| `domain/repository` | 8 repository interfaces | — |
| `di` | `AiModule`, `CameraModule`, `DatabaseModule`, `StorageModule`, `VisionModule` | Hilt wiring |

**Still-unused path:** `feature/*` does not touch
`PairConfigRepository`, or `QuestionLogRepository`; the
`pair_configs`, and `question_logs` tables have no read
or write path from any screen. `memories` is now **read** by `feature/home`
(`observeAll()`, Task 5.1) and **written** by the conversation feature through
the Task 4.7 pipeline → `MemoryMapper`/`MemoryRepository` (Task 5.1); the
`reminders` table is **read** by `feature/home` (`ReminderRepository.observeAll()`,
Task 5.4) and **written** by the Task 5.8 durability worker (Task 5.11),
so both `memories` and `reminders` are live on both sides.
`UnknownPersonRepository` is written by the
recognition engine but never read by any screen.

---

## 3. Feature Audit

Status rubric: **Not Started** (absent / throws), **Skeleton** (structure but no
behavior), **Partial** (works but incomplete / sample data / unconsumed),
**Complete** (fully wired, persisted, usable), **Broken** (present in source but
does not compile).

| # | Feature | Status | Why (evidence) |
| - | ------- | ------ | -------------- |
| 1 | **Splash / App entry** | **Partial** | `SplashViewModel` delays 2 s → `NavigateToHome`; `AppNavHost` pops to Home. Works. But no session/onboarding gate — goes straight Home. |
| 2 | **Onboarding** | **Not Started** | `OnboardingScreen` = `Text("Onboarding Screen")`; `OnboardingViewModel` holds an empty `Ready` state. No content. Also **no UI entry point** (route registered, Home has no button). |
| 3 | **Patient dashboard (Home)** | **Partial** | Real dashboard UI (clock loop, greeting, orientation, memory cards, quick actions). **Since Task 5.1 the memory sections are Room-backed**: `HomeViewModel` observes `MemoryRepository.observeAll()` (combined with the 60 s clock) and `HomeMemoryMapper` maps entities to cards (title from summary, `Today`/`Yesterday`/`MMMM d`, newest-first, newest positive memory). **Since Task 5.4 the next-reminder card is Room-backed too**: `HomeReminderMapper` maps `ReminderRepository.observeAll()` to the next future/overdue reminder. Reminders/Settings/Onboarding still have no entry point. |
| 4 | **People management** | **Complete** | **Now fully Room-backed and reachable.** `PeopleViewModel` maps `observePeopleWithFaceCount()` (real SQL `LEFT JOIN` aggregation — the "registered angles" count is real). `RegisterPersonViewModel.insert()` writes a real `PersonEntity`; `EditPersonViewModel` loads + `update()`s; `PersonDetailViewModel` combines `observePerson` + `observeByPersonId` and `delete()`s (FK CASCADE cleans `face_captures`/`face_embeddings` rows). Reachable from Home via the "Family & Friends" quick action. |
| 5 | **Face registration wizard** | **Complete** | Real state machine (Capture/Preview, back/next/retake) in `FaceRegistrationUiState` + `FaceRegistrationViewModel`. **Completion is derived from persisted embeddings** (`observeByPersonId`), survives process death (`resumeToFirstUncaptured`), "Next" is gated on the current angle being captured (`CaptureStep.currentStepCaptured`), and `onRetake` deletes the person's captures + embeddings then restarts at FRONT. Progress no longer fake. |
| 6 | **Camera capture + face detect** | **Complete** | CameraX preview bind, ML Kit `FaceDetector` (FAST + all landmarks), head-pose Euler angles, bounding boxes, permission gate, `STRATEGY_KEEP_ONLY_LATEST`, `Mutex`-serialized per-frame detect, `ImageProxy` always closed. **Capture pipeline:** `FaceCaptureValidator` (no/multiple/too-small face, excessive rotation, missing landmarks) → dedupe via `getByPersonAndAngle` → real photo → `FaceEmbeddingEngine` inference **before** persisting → inserts `FaceCaptureEntity` + `FaceEmbeddingEntity` → `onCaptured`. Rejections surfaced via `errorMessage` snackbar. Image file deleted on embedding failure. **Exception path in `capturePhoto` is swallowed** by `onError = { }` in `CameraPreviewScreen.kt:98`. |
| 7 | **Face embedding / recognition** | **Complete** | Real `TFLiteFaceEmbeddingEngine` (FaceNet 512-dim, `Dispatchers.Default`) and a **real `FaceRecognitionEngineImpl`** (cosine similarity, injectable threshold 0.75, persists `UnknownPersonEntity`) plus a full `RecognitionViewModel` + `RecognitionScreen` + route. **Compiles and is reachable** from Home "Who Is This?". DI is correct: the threshold is supplied by `AiModule` via a `@Named("faceMatchThreshold")` provider — the earlier bare `Float` constructor parameter made Hilt fail. |
| 8 | **Conversation** | **Partial** | Real capture flow: `AudioRecorder` (Task 3.1) → streaming Vosk `core/speech` engine (Task 3.2) → `ConversationSession` (Task 3.3, start/pause/resume/stop, live transcript screen) → **`ConversationArtifact` (Task 3.4)** — every ended session is finalized by `ConversationBuilder` and emitted on `ConversationController.artifacts` → **`ConversationSummary` (Task 4.1)** — a `GemmaSummarizationEngine` summarizes the artifact off the main thread → **`KeywordExtractionResult` (Task 4.2)** — a deterministic `RuleBasedKeywordExtractionEngine` extracts typed keywords/entities from the summary → **`MemoryDraft` (Task 4.3)** — a deterministic `MemoryBuilder` combines summary + keywords + metadata into an immutable draft → **`MemoryEntity` (Task 4.4)** — a `MemoryMapper` converts the draft field-for-field and the existing `MemoryRepository`/`MemoryDao` persist it to Room (in-memory-Room instrumented test).   **Wired end-to-end (Task 5.1)**: `ConversationCaptureViewModel` collects `ConversationController.artifacts` and runs each artifact through `ConversationMemoryProcessor` → `ConversationMemoryPipeline` → `MemoryMapper` → `MemoryRepository.insert`, so an ended conversation becomes a persisted memory; snackbar-only messages (`"Saving memory..."`, `"Memory saved"`, stage-safe failures) reuse the existing `SnackbarHost`. |
| 9 | **Memory management & search** | **Not Started** | `MemoryScreen` = stub. The Task 4.5 `core/memory/search` engine is a real, bound, repository-backed search implementation (19 pure-JVM tests) but no screen or ViewModel calls it; the Task 4.6 `core/memory/question` repeated-question detector (24 pure-JVM tests) is likewise bound but unconsumed; the legacy `MemorySearchEngine` contract stays contract-only. `MemoryRepository` + `QuestionLogRepository` still unused by any feature. |
| 10 | **Reminders** | **Partial (write+read, no UI entry)** | Write path live since Task 5.11: `ReminderEngine`/`DeterministicReminderEngine` (`core/memory/reminder`) bound in `MemoryModule`, invoked by `ConversationArtifactProcessor` after every successfully saved conversation → `ReminderMapper` → `ReminderRepository.insert` (best-effort, at-least-once aware). Read path live since Task 5.4: Home next-reminder card reads `ReminderRepository.observeAll()` via `HomeReminderMapper`. `RemindersScreen` is still a stub; `RemindersViewModel` = `Ready`. No dedicated UI entry point. |
| 11 | **Emergency** | **Not Started** | `EmergencyScreen` = stub; `EmergencyViewModel` = `Ready`. No count/action. |
| 12 | **Settings / caregiver pairing** | **Not Started** | `SettingsScreen` = stub. `PairConfigRepository` + `PairConfigEntity` unconsumed. `SyncEngine` contract only. No UI entry point. |
| 13 | **Unknown-person + caregiver review + sync** | **Partial (write only)** | `UnknownPersonEntity` is **written** by `FaceRecognitionEngineImpl.persistUnknown()` (UNREVIEWED, empty context keywords, no summary) during recognition when no known match is found. **No read path, no caregiver review UI, no sync.** |

**Completeness note (brutal accuracy):** People, the registration wizard, the
camera/embedding pipeline and the recognition flow are genuinely E2E, persisted
and reachable. The 3 real AI engines other than face are bound but still
unconsumed; the `memories` and `reminders` tables are live on both read and
write sides (Home reads; conversation flow writes).

---

## 4. Database Audit — (Room v2, `memory_assistant.db`)

### 4.1 Schema

| Table | Entity | PK | FKs / indexes | Consumed by a screen? |
| ----- | ------ | -- | ------------- | --------------------- |
| `people` | `PersonEntity` | `personId` | — | ✓ People list/detail/register/edit (read+write); written by FaceRegistration/Camera indirectly |
| `face_embeddings` | `FaceEmbeddingEntity` | `embeddingId` | `personId → people ON DELETE CASCADE` idx | ✓ Camera writes; wizard + recognition read (`getAll`, `observeByPersonId`, `getByPersonAndAngle`) |
| `face_captures` | `FaceCaptureEntity` | `captureId` | `personId → people CASCADE` idx | ✓ Camera writes; wizard/detail read (`observeByPersonId`, count via JOIN) |
| `memories` | `MemoryEntity` | `memoryId` | `personId → people CASCADE` idx | ✗ |
| `reminders` | `ReminderEntity` | `reminderId` | — | ✓ read (Home next-reminder card, Task 5.4) + write (conversation durability worker, Task 5.11) |
| `unknown_people` | `UnknownPersonEntity` | `unknownPersonId` | — | ✗ write-only (engine persists during recognition; no read path) |
| `question_logs` | `QuestionLogEntity` | `questionId` | `matchedMemoryId → memories SET_NULL` idx | ✗ |
| `pair_configs` | `PairConfigEntity` | `pairToken` | — | ✗ |

### 4.2 Schema design quality
- ✅ **Versioned** at v2 with `exportSchema = true`; schema artifacts committed
  (`app/schemas/1.json`, `2.json`).
- ✅ **Explicit migration**: `MIGRATION_1_2` creates `face_captures` + its
  `personId` index — this **is complete** because v1 already contained
  `face_embeddings` (verified in `1.json`), so v2's only delta is `face_captures`.
- ✅ **Type converters**: `LocalDateTime` (ISO_LOCAL_DATE_TIME), `FloatArray`↔
  `ByteArray` (big-endian 4-byte floats), `List<String>` (kotlinx JSON). All used.
- ✅ **FKs with sensible referential actions** (CASCADE / SET_NULL).
- ⚠️ **Weaknesses:**
  - **2 of 8 tables are still write- and read-unreachable** (`question_logs`,
    `pair_configs`); `memories` is write-/read-reachable through the Task 4.4
    `MemoryRepository`/`MemoryMapper` + Home (read) and the Task 4.7 pipeline
    (write); `reminders` is write-/read-reachable through the Task 5.4 read path
    + the Task 5.11 write path; `unknown_people` is write-only.
  - **Orphaned image files**: deleting a person or retaking the wizard removes
    the DB rows (FK CASCADE / explicit deletes) but **nothing deletes the
    `.jpg` files** under `filesDir/face_captures/{personId}`; recognition
    snapshots under `filesDir/recognition_captures` also accumulate forever.
  - `FloatArray` stored as a raw `ByteArray` blob — no vector index;
    recognition is an **O(n) full scan** of all `face_embeddings` per query.
  - No DB-level privacy: embeddings, memories, and summaries stored
    **plaintext** inside a **backup-enabled** app with **empty backup rules**
    (no exclusions).
  - ~~`PersonEntity.highestConfidenceScore` is never written by any code; the
    recognition engine does not update it on match.~~ **Resolved** (Task 7.2):
    `FaceRecognitionEngineImpl.updateHighestConfidenceIfNeeded()` now persists
    the score on match, best-effort.
  - `isApprovedByCaregiver` is a Boolean; `PersonMappers.caregiverStatus()`
    maps it to APPROVED/UNREVIEWED only — **REJECTED is unreachable** from the
    schema. **Deferred to Phase 8** (Task 7.3): the current Boolean model
    intentionally represents a binary approval workflow; no confirmed product
    requirement or existing user flow requires a third REJECTED state for
    `PersonEntity`. Schema migration deferred until a concrete caregiver
    rejection flow is specified.
  - `ReminderEntity` has a single `reminderTime`; no `scheduledAt` vs
    `reminderTime` distinction, no `updatedAt`.

---

## 5. AI Architecture Audit

### 5.1 Contracts (interfaces in `core/ai/contracts`)

| Engine | Contract method(s) | Implementation today |
| ------ | ------------------ | -------------------- |
| `FaceEmbeddingEngine` | `generateEmbedding(snapshotPath)` → `FaceEmbeddingResult` | ✅ `TFLiteFaceEmbeddingEngine` (real) — **consumed** by `CameraViewModel` |
| `FaceRecognitionEngine` | `generateEmbedding`, `recognize()` → `RecognitionResult` | ✅ `FaceRecognitionEngineImpl` (real) — **wired, compiles, reachable** |
| `SpeechRecognitionEngine` | `recognizeSpeech(audioFilePath)` → `SpeechTranscript` | ✅ `VoskSpeechRecognitionEngine` (real) — **unconsumed** |
| `SummarizationEngine` | `summarize(transcript)` → `ConversationSummary` | ✅ `GemmaSummarizationEngine` (real) — **unconsumed** |
| `KeywordExtractionEngine` | `extractKeywords(text)` → `[ExtractedKeyword]` | ✗ **no impl** (contract only; placeholder removed) |
| `MemorySearchEngine` | `search(query)` → `[MemorySearchResult]` | ✗ **no impl** on this contract; the real search engine is the Task 4.5 `core/memory/search/MemorySearchEngine` (repo-backed, bound in `MemoryModule`) |
| `ReminderEngine` | `extractReminder(transcript)` → `ReminderResult` | ✅ real `core/memory/reminder/ReminderEngine` (`DeterministicReminderEngine`, bound in `MemoryModule`, consumed by the Task 5.8 durability worker) — this legacy contract stays a contract-only shell (Task 5.11) |
| `SyncEngine` | `sync` patient/caregiver → `SyncResult` | ✗ **no impl at all** (contract only) |

### 5.2 Real engines (impl)
- **Streaming speech recognition** (`core/speech`:
  `VoskSpeechRecognitionEngine` → `SpeechModelLoader`): consumes
  `Flow<PCMChunk>` (16 kHz mono PCM-16, Task 3.1 `core/audio` contract), feeds
  each chunk into a reused Vosk `Recognizer` on `Dispatchers.Default`, and
  emits `Partial` / `Final` `SpeechRecognitionResult`s with optional
  per-word confidence. Sessions are `Mutex`-serialized and `reset()` between
  uses; the model is loaded once with typed `MODEL_NOT_AVAILABLE` /
  `MODEL_LOAD_FAILURE` / `INFERENCE_FAILURE` errors — no fabrication, no text
  processing, no persistence. Pure-JVM tested via internal seams. See
  `docs/speech_recognition.md`. **Consumed** by the Task 3.3
  `ConversationSession`; the conversation flow finalizes into a
  `ConversationArtifact` (Task 3.4, no Gemma yet).
- **Conversation session** (`feature/conversation/session`:
  `ConversationSessionImpl` → `AudioRecorder` + `SpeechRecognitionEngine`):
  coordinates capture ⇄ recognition — `start`/`pause`/`resume`/`stop`,
  hot `Flow<SpeechTranscript>` (partials + finals), `ConversationState`,
  monotonic elapsed time, typed `ConversationException`, and a `Singleton`
  `ConversationController` that assembles `liveTranscript` and surfaces errors
  to the capture screen. A fresh scope per session, cancelled on every exit
  path; no main-thread work. Pure-JVM tested (session + controller +
  assembler). See `docs/conversation_session.md`. **No summarization,
  keywords, or persistence** — transcripts are shown and discarded.
- **Conversation artifact** (`core/conversation`:
  `ConversationBuilder` → `ConversationArtifact`): per-session assembler that
  accepts `SpeechTranscript`s (partials → `partialTranscriptHistory`, finals →
  `fullTranscript`), stamps `startTime`/`endTime`/`durationMillis`, and returns
  an immutable artifact from `finish()`; typed `ConversationArtifactException`
  on accept/finish-after-completion and negative durations. Pure-JVM tested via
  the clock seam. See `docs/conversation_artifact.md`. **Consumed** by
  `ConversationController` (Task 3.4), which creates a builder per
  `SessionStarted` and emits the finished artifact on `artifacts` for
  `SessionStopped` **and** recognition `Error`. **No summarization, keywords,
  or persistence.**
- **Summarization engine** (`core/memory`: `GemmaSummarizationEngine` →
  `SummaryModelLoader` + `SummaryModelSource` → MediaPipe `LlmInference`):
  accepts the Task 3.4 `ConversationArtifact` (only `fullTranscript`), builds
  the JSON prompt internally, runs blocking `generateResponse` on
  `Dispatchers.Default`, parses with an escaped-string-aware JSON extractor, and
  returns an immutable `ConversationSummary` (title, summary, bulletPoints,
  generatedAt, processingTimeMillis, modelVersion) — stamped via internal clock
  and generator seams for pure-JVM tests. Model loaded once (synchronized),
  reused for the process lifetime; typed `MODEL_NOT_AVAILABLE` /
  `MODEL_LOAD_FAILURE` / `INVALID_INPUT` / `INFERENCE_FAILURE` / `PARSE_FAILURE`
  via `SummarizationResult`; cancellation propagates. See
  `docs/summarization.md`. **Consumed by nothing yet** (bound in
  `di/MemoryModule`); **no keywords, no memory creation, no persistence.**
- **Keyword extraction engine** (`core/memory`: `RuleBasedKeywordExtractionEngine`
  → `KeywordExtractionEngine`): accepts the Task 4.1 `ConversationSummary` and
  returns an immutable `KeywordExtractionResult` — a flat deduplicated keyword
  index plus typed `people`/`places`/`dates`/`times`/`actions`/`topics` lists
  and `processingTimeMillis`. Deterministic, rule-based and pure-JVM (no LLM):
  dates/times via compiled regexes (canonical `yyyy-MM-dd` / 24h `HH:MM`),
  places via a phrase lexicon, actions via a surface→base verb map, people via
  capitalized-word runs, and remaining tokens as `TOPIC`/`UNKNOWN`; everything
  stop-word filtered, normalized and sorted (mentions desc, value asc). Typed
  `KeywordExtractionException.INVALID_INPUT` for a summary with no text; a
  stop-word-only summary yields a valid empty result. See
  `docs/keyword_extraction.md`. **Consumed by nothing yet** (bound in
  `di/MemoryModule`); **no memory creation, no persistence.**
- **Memory builder** (`core/memory/builder`: `MemoryBuilder` →
  `MemoryBuilderImpl` + `MemoryIdGenerator`/`UuidMemoryIdGenerator`): accepts a
  Task 4.1 `ConversationSummary` + Task 4.2 `KeywordExtractionResult` (+
  optional `MemoryBuildMetadata`) and returns an immutable `MemoryDraft` that
  mirrors the `memories` table (memoryId, personId, title, summary, keywords,
  dateTime, location, importanceScore, sourceType, isPendingReview,
  isPositiveMemory). Deterministic: `memoryId` via the injected ID generator, a
  pinned `SourceType.CONVERSATION`, default importance `0.5f`, pending review
  derived from the person id, and the conversation timestamp preserved from
  `generatedAt` (UTC → `LocalDateTime`). Typed validation: `UNSUPPORTED_SOURCE`,
  `MISSING_TITLE`, `EMPTY_SUMMARY`, `INVALID_PERSON_ID`,
  `INVALID_IMPORTANCE_SCORE`, returned as `MemoryBuildResult.Failure`. See
  `docs/memory_builder.md`. **Consumed by nothing yet** (bound in
  `di/MemoryModule`); persistence happens in Task 4.4.
- **Memory repository / mapping boundary** (`data/mapper`:
  `MemoryMapper` → `MemoryRepositoryImpl` → `MemoryDao` → Room):
  `MemoryMapper.toEntity()` maps a Task 4.3 `MemoryDraft` onto the Room
  `MemoryEntity` field-for-field (memoryId, personId, summary, keywords,
  dateTime, location, importanceScore, sourceType, isPendingReview,
  isPositiveMemory) and `toDraft()` maps back (title is reconstructed from the
  summary — the `memories` table has no title column, documented not silently
  dropped; `importanceScore` falls back to the builder default for legacy
  NULLs). The existing authoritative `MemoryRepository` contract and
  `MemoryRepositoryImpl` are reused verbatim (suspend/Flow, DAO-delegating,
  bound in `di/DatabaseModule`); keywords keep the existing `StringListConverter`
  JSON format and `LocalDateTime` the existing converter. Persistence failures
  (e.g. FK `personId` → `people` CASCADE) propagate unchanged per the codebase
  repository convention — no second result/error architecture. See
  `docs/memory_repository.md`. Exercised by an in-memory-Room instrumented
  test; **not yet called by any screen/use case**.
- **Memory search engine** (`core/memory/search`: `MemorySearchEngineImpl` →
  `MemoryRepository`): deterministic, read-only search over persisted memories.
  Queries are `MemorySearchQuery` (textQuery, personId, startDate/endDate,
  keywords, limit — all optional, AND-combined); `personId` filters at the
  repository via `observeByPersonId`, other dimensions filter in memory (the
  current repository/DAO contract offers no server-side text/keyword/date
  query — documented limitation, no DAO bypass). Text is case-insensitive and
  whitespace-normalized; tokens match stored keywords (exact or ≥3-char
  partial), summary/location words (exact or ≥3-char prefix), or the person id.
  Ranking is a documented weighted formula (`MemoryMatchReason` base weight +
  5/exact keyword + 3/partial keyword + 1/summary word) with a strict
  score→date→id total order. Typed `MemorySearchException` (InvalidDateRange,
  InvalidLimit); empty DB / empty query return empty/`UNRESTRICTED`. See
  `docs/memory_search.md`. **Consumed by nothing yet** (bound in
  `di/MemoryModule`); 19 pure-JVM tests.
- **Repeated-question detector** (`core/memory/question`:
  `RepeatedQuestionDetectorImpl` → `QuestionLogRepository`): read-only, reusable
  detection of whether a question repeats one asked within a configurable
  window. Inputs `queryText`, `currentTime`, `repeatWindowMillis` (default
  10 min) and `similarityThreshold` (default 0.5); `QuestionNormalization`
  lowercases (Locale.ROOT), trims, expands a fixed contraction table, strips
  punctuation, collapses whitespace, tokenizes and removes stop words — no
  LLM/cloud. Each eligible log (timestamp ≥ currentTime − window, inclusive)
  is compared by token-set Jaccard `|A∩B|/|A∪B|` (empty sets → 0.0); highest
  score wins, ties break newest-timestamp-first then ascending `questionId`.
  `repeatCount` is read from the matched `QuestionLogEntity.repeatCount` (the
  engine never writes/increments — the caller records the new question or
  bumps the counter via the existing repository). Typed
  `RepeatedQuestionException` (EmptyQuery/InvalidWindow/InvalidThreshold).
  Queries `QuestionLogRepository.observeAll()` only — no DAO bypass; O(n)
  in-memory filtering documented. See `docs/repeated_question_detection.md`.
  **Consumed by nothing yet** (bound in `di/MemoryModule`); 24 pure-JVM tests.
- **Recognition engine** (`core/vision`: `RecognitionEngineImpl` →
  `FaceEmbeddingEngine` + `EmbeddingComparator` + repositories): orchestrates
  `AlignedFaceImage` → embed → gallery scan (single pass, fixed top-5
  per-person candidate table) → threshold decision. Returns `KNOWN`/`UNKNOWN`/
  `ERROR` with ranked top-5 `RecognitionCandidate`s, `bestMatch`, and
  `inferenceTimeMillis`. **No unknown-person persistence, no Room writes, no
  repository mutation** (a later milestone), and no direct DAO access. See
  `docs/recognition_engine.md`. **Consumed by nothing yet** — foundation for
  the future recognition screen.
- **Cosine similarity comparison** (`core/vision`:
  `CosineSimilarityComparator` → `EmbeddingComparator`): compares exactly two
  `FaceEmbedding` vectors — validates size/emptiness/finiteness/magnitude,
  single-pass `Double`-accumulated cosine similarity, `distance =
  1 - similarity`, `matched = similarity >= threshold`, typed
  `EmbeddingComparisonException` on invalid input. Pure math, stateless,
  zero-allocation; no recognition, no database, no `Person` objects. See
  `docs/cosine_similarity.md`. **Consumed by nothing yet**; foundation for the
  future recognition/matching task.
- **Aligned-face FaceNet embedding** (`core/vision`: `TFLiteFaceEmbeddingEngine`
  → `FaceModelLoader`): consumes the Task 2.3 `AlignedFaceImage` (already
  160×160, upright), builds a `[1,160,160,3]` `FLOAT32` tensor normalized to
  `[-1,1]`, runs 512-dim FaceNet on `Dispatchers.Default`, reuses input/output
  buffers across calls, and measures inference time. `FaceModelLoader`
  (`@Singleton`) loads `face_embedding.tflite` once, validates tensor shapes,
  and surfaces a typed `MODEL_NOT_AVAILABLE` error when the asset is absent —
  no fabrication. See `docs/face_embedding.md`. **Consumed by nothing yet**;
  this is the foundation for the future recognition/matching task.
- **FaceNet embedding** (`TFLiteFaceEmbeddingEngine` → `FaceEmbeddingGenerator`
  → `FacePreprocessor` + `FaceModelLoader`): center-crop → 160×160, normalize to
  [-1,1], run 512-dim FaceNet. Model optional (`face_embedding.tflite` in
  assets). Returns `ModelNotAvailableError` if missing; **no fabrication.** Runs
  on `Dispatchers.Default`. **Consumed** by `CameraViewModel`.
- **Face recognition** (`FaceRecognitionEngineImpl` + `FaceRecognitionConfig`):
  query embedding → **single-pass O(n)** cosine-similarity scan over every
  stored embedding → highest score wins → threshold decision
  (`DEFAULT_MATCH_THRESHOLD = 0.75f`). At/above → `RecognizedPerson` (resolved
  through `PersonRepository`); below/empty → persists `UnknownPersonEntity`
  (UNREVIEWED) and returns `UnknownPerson`. **Robustness:** corrupt rows
  (wrong length, NaN/Inf, zero norm) skipped per-row; missing person row falls
  back to unknown; model failure propagates as a typed `ModelNotAvailableError`
  cause; embeddings never logged. Runs on `Dispatchers.Default`. **The matched
  embedding is never exposed** — `RecognizedPerson` carries only
  id/name/relationship/confidence/angle. **Threshold is injected** via
  `AiModule`'s `@Named("faceMatchThreshold")` provider (Hilt previously failed
  on the bare `Float` parameter).
- **Vosk speech-to-text** (`VoskSpeechRecognitionEngine` + `SpeechModelLoader`):
  16 kHz mono PCM, chunked (8 KB), RIFF header strip, `finalResult`; model from
  `assets/vosk-model-en-us` or `filesDir/vosk-model`. **unconsumed.**
- **Gemma summarization** (`GemmaSummarizationEngine` + `GemmaModelLoader`):
  prompt → `LlmInference.generateResponse`, robust escaped-string-aware JSON
  extraction. Model `gemma_model.gguf` in assets or `filesDir`. **unconsumed.**
- **Reminder extraction** (`core/memory/reminder`: `DeterministicReminderEngine`
  → `ReminderEngine`): deterministic, rule-based, no LLM. Accepts the
  conversation transcript + an anchor date, and produces a typed
  `ReminderExtractionResult` (`Success`/`NoReminder`/`Failure`). Recognizes
  `remind`/`reminder`/`don't forget`/`do not forget` intent plus medication
  phrasing (`take … medicine/meds/pills/tablets`); resolves **explicit absolute
  times only** (12 h with `a.m./p.m./am/pm`, 24 h `HH:mm`, ISO dates) and
  **rejects relative-day references** (`today`/`tomorrow`/`tonight`/`yesterday`)
  and unresolvable inputs as `NoReminder`. The sentence containing the intent is
  isolated with a dot scanner that never splits on `a.m.`/`p.m.`; the reminder
  title is the remaining sentence with time/date text stripped, trailing noise
  words removed, and a `"Reminder"` fallback. Fully deterministic (fixed seed
  UUID from conversation + scheduled time + title). Bound in `MemoryModule`,
  **consumed** by `ConversationArtifactProcessor` (Task 5.11). See
  `docs/reminder_extraction.md`. 12 pure-JVM tests.

### 5.3 Strengths
- Typed error model across the whole AI layer (`AIError`, `ModelNotAvailableError`,
  `ModelLoadError`, `SpeechRecognitionError`, `SummarizationError`,
  `RecognitionError`, `SearchError`, `SyncError`).
- Models are **optional at build time** — engines return typed "missing model"
  errors instead of crashing or hallucinating; no fake outputs anywhere.
- Face recognition is a genuine implementation with defensive per-row handling
  and a configurable threshold, and it satisfies the "never expose embeddings"
  rule at the UI boundary.

### 5.4 Weaknesses
- **STT + summarization are consumed** by the conversation feature, but the
  speech recognition engine is used only through the conversation pipeline — no
  standalone speech-to-text capability is exposed.
- **2 remaining stub screens** — Reminders and Emergency are placeholder text.
- **Sync has no transport** — the sync domain is implemented but `NoSyncTransportProvider`
  always returns an error; a real transport is needed for caregiver sync to work.

---

## 6. UI Audit

### 6.1 Design system
- **Real and consistent:** `core/ui/theme` (Color, Type + `cardTitle()`/`cardBody()`
  extension typography, Spacing, Elevation, CornerRadius, Size, AnimationDurations,
  Accessibility) + `core/ui/components` (AppScaffold/TopBar, buttons
  `Primary/Secondary/Danger/ExtendedFAB`, cards, `EmptyState`, `LoadingIndicator`,
  `SectionHeader`, `QuickActionButton`, `EmergencyButton`, `ConfirmationDialog`,
  `LargeClock`, `CaregiverStatusBadge`).
- **Material 3**, dynamic color + dark theme.
- **Accessibility:** tokens exist; the camera/recognition `Canvas` overlays still
  have **no semantics** (`contentDescription` per face region missing).

### 6.2 Actual screens vs skeleton
- **Realizable & productive:** Home dashboard, CameraPreview (real-time `FaceOverlay`
  + status panel + error snackbar), People list/detail/form (Room-backed),
  FaceRegistration wizard (DB-derived), Recognition screen (fully wired),
  Conversation (real-time STT + durable artifact processing → memory/reminder),
  Memory search/browse/detail (Room-backed), Onboarding (5-step flow),
  Settings (sync status surface).
- **Placeholder (`"X Screen"`):** Reminders, Emergency — **2 of the 15 destinations** are stubs.

| Screen | Real UI | Data-driven | Notes |
| ---- | ------- | ------------ | ---- |
| Splash | ✓ | ✓ timer | |
| Onboarding | ✓ 5-step flow | ✓ DataStore (first-launch flag) | |
| Home | ✓ dashboard | ✓ Room memories + Room reminders | |
| PeopleList | ✓ | ✓ Room (face-count JOIN) | reachable via Home "Family & Friends" |
| PersonDetail | ✓ | ✓ Room + capture count | delete cascades DB rows |
| RegisterPerson | ✓ | ✓ Room insert | |
| EditPerson | ✓ | ✓ Room load/update | |
| FaceRegistration wizard | ✓ | ✓ persisted embeddings | retake wipes DB rows |
| CameraPreview | ✓ | ✓ real Room write | error path uses snackbar |
| Recognition | ✓ | ✓ Room + engine + score persistence | reachable via Home "Who Is This?" |
| Conversation | ✓ capture screen | ✓ session live + memory + reminder persisted | start/pause/resume/stop, elapsed, live transcript |
| Memory | ✓ search + browse + detail | ✓ Room-backed | text/person/date filtering |
| Reminders | ✗ stub | ✗ | |
| Emergency | ✗ stub | ✗ | |
| Settings | ✓ sync status surface | ✓ DataStore + sync domain | sync button present (no transport) |

---

## 7. UI Placeholders (expanded detail)

(Placeholder strings are exactly `Text(text = "... Screen")` in each file.)

### 7.1 Placeholders list
| File | Content |
|------|--------|
| `feature/reminders/RemindersScreen.kt` | `Text(text = "Reminders Screen")` |
| `feature/emergency/EmergencyScreen.kt` | `Text(text = "Emergency Screen")` |

### 7.2 Deficiencies
- No loading/error/empty states on Home dashboard (single `Dashboard` branch;
  `Loading` is dead because the clock loop always emits Dashboard).
- `CaptureStep.IllustrationPlaceholder` and `FaceRegistrationPreview.PreviewThumbnail`
  render **labeled placeholder boxes ("Illustration placeholder" / "Image")**, not
  the actual captured photos.
- Face-overlay `Canvas` boxes have no `contentDescription`/accessibility semantics
  (both Camera and Recognition screens).
- Home quick actions hardcode the 5 visible destinations; Reminders and
  Emergency are dead-end placeholders.

---

## 8. Technical Debt

| Debt | Severity | Where |
|------|----------|-------|
| **Orphaned `.jpg` files** on person delete / wizard retake / recognition snapshots (DB rows removed, files never cleaned). `FileStorageManager` abstraction exists but is **not yet migrated** into all feature call sites | High | `PersonDetailViewModel`, `FaceRegistrationViewModel.onRetake`, `RecognitionViewModel`, `core/storage/FileStorageManager.kt` |
| **Reminders are written but never fire** — the Task 5.11 write path + Task 5.4 read card exist, but there is **no notification/scheduling layer** (no AlarmManager/WorkManager), no dedicated Reminders screen, and no UI entry point | Medium | `feature/home/HomeViewModel.kt`, `feature/reminders/RemindersScreen.kt` |
| **Artifact processing is tied to the conversation screen lifetime** — Task 5.1 collects `ConversationController.artifacts` inside `ConversationCaptureViewModel` (`replay = 0`, `DROP_OLDEST`); an artifact emitted after the collector is cancelled cannot be recovered by this UI consumer, and an in-flight pipeline run is cancelled when the ViewModel is cleared. Background durable processing is documented future work, not solved | Medium | `feature/conversation/session/ConversationCaptureViewModel.kt`, `ConversationController` |
| **2/8 tables are fully dead** (`question_logs`, `pair_configs`) | Medium | `data/` |
| `onError = { }` swallows camera frame-analysis failures | Low | `CameraViewModel.kt:68` |
| **Emergency screen is a placeholder** | Low | `feature/emergency/EmergencyScreen.kt` |
| **Reminders screen is a placeholder** | Low | `feature/reminders/RemindersScreen.kt` |

---

## 9. Security Audit

| Item | Finding |
|------|---------|
| Permissions (manifest) | Only `android.permission.CAMERA`; camera declared `required=false`. **No `INTERNET`** → on-device data stays on device. |
| `allowBackup` | `android:allowBackup="true"`, `dataExtractionRules="@xml/data_extraction_rules"`, `fullBackupContent="@xml/backup_rules"`. Both files are **effectively empty** (`<full-backup-content />`, `<cloud-backup />`) → **no exclusions**: face `.jpg`s, 512-dim embeddings, unknown-person snapshots, the plaintext DB, and any downloaded model (Vosk/Gemma copies land in `filesDir`) are all backed up to the user's Google account. |
| Data-at-rest | Room data **encrypted at rest** via SQLCipher 4.9.0 (key derived from AndroidKeyStore). Face images stored as raw `.jpg` in `filesDir/face_captures` (not encrypted). |
| In-transit | No networking code and no INTERNET permission — no attack surface today. |
| Model assets | Model files are optional; if placed in `filesDir` (Gemma/Vosk resolution) they are included in backup too. |
| Permission model | Camera only; runtime gate via `ActivityResultContracts.RequestPermission` (Camera + Recognition screens). |
| Embedding handling | `FaceRecognitionEngineImpl` never logs embeddings; the ViewModel/UI never receives them (`RecognizedPerson`/`RecognitionUiState` carry no embedding). ✅ |
| `PairConfigEntity` (caregiver phone/name) | Not written/used anywhere. When sync is built, must gate access (no auth, no encryption today). |

---

## 10. Performance Audit

| Area | Finding |
|------|---------|
| Camera preprocessing | `STRATEGY_KEEP_ONLY_LATEST` + `Mutex` serialization: good, prevents backlog. |
| ML Kit faces | Runs on ML Kit background threads; `suspendCancellable`-style wrap keeps main thread clear. |
| Image frame closure | `FrameAnalyzer` always closes `ImageProxy` in `finally` and on cancellation — no leak. ✅ |
| Embedding inference | `Dispatchers.Default`, blocking `interpreter.run`, one at a time. 5-angle registration → 5 inferences; each recognition adds 1. Acceptable, but unthrottled. |
| Recognition matching | `withContext(Dispatchers.Default)`, **single-pass O(n)** over all `face_embeddings`; no vector index (full scan per query). Degrades linearly with gallery size. |
| Unknown-person persist | One Room insert per unrecognized capture — fine. |
| Summarization / STT | Blocking Vosk/Gemma on `Dispatchers.Default`; heavy but off the main thread; unconsumed. |
| Home clock loop | `while(true) { delay(60_000) }` — lightweight, cancelled on ViewModel clear. |
| Big-picture | AI and DB are the slow parts; not yet end-user-visible. No profiling/benchmarks. |

---

## 11. Architecture Score (1–10, × 9 dimensions)

| Dimension | Score | Rationale |
|-----------|:---:|-----------|
| 1. Clean layering (feature / domain / data / core / di) | **8** | People, camera, registration and recognition flow through `domain/repository`; recognition engine consumes 3 repositories; Home memory sections read `MemoryRepository`, the conversation feature persists via the pipeline → repository (Task 5.1), and reminders flow core-engine → mapper → repository (Tasks 5.11/5.4). Remaining layering gap: reminders have no dedicated screen/entry point. |
| 2. Consistency / conventions | **7** | Consistent naming, KDoc, sealed UI-state, per-feature pattern. The `impl` set is now the only engine set (placeholders removed). |
| 3. Persistence / migration maturity | **7** | v2 schema, complete `MIGRATION_1_2`, converters, schemas committed, real read/write on people/captures/embeddings + aggregation query. Still 2 dead tables (`question_logs`, `pair_configs`) + orphaned files (migration to `FileStorageManager` pending) + O(n) scan. |
| 4. AI / on-device ML | **7** | Face recognition is a real, defensive implementation wired through the stack, builds and is reachable (injectable threshold). STT/LLM real but unconsumed; the reminder capability is now real and consumed (Task 5.11); `SyncEngine` is contract-only (no impl, no binding). |
| 5. UI / design system | **7** | Excellent design system + real Home/Camera/People/Wizard/Recognition/Conversation/Memory/Onboarding/Settings UI. Only 2/15 screens are stub text (Reminders, Emergency). |
| 6. Test coverage | **8** | 609 pure-JVM unit tests across the vision core, speech core, conversation session/controller, conversation artifact builder, summarization engine, keyword extraction engine, memory builder, memory search engine (19 tests), repeated-question detector (24 tests), conversation-memory pipeline (22 tests), conversation memory processor, home memory mapper, reminder extraction engine, reminder mapper, durability worker, sync domain (16 tests), registration flow reducer (15 tests), database encryption migrator (5 tests), embedding matcher equivalence tests (12 tests), and face recognition engine score persistence (4 tests). Plus Room instrumentation. No UI/Compose tests yet. |
| 7. Security / privacy | **5** | No INTERNET is great; embeddings never logged/exposed. But backup-enabled plaintext DB with **empty** exclusion rules includes face data. |
| 8. Performance | **7** | Camera threading + ImageProxy correctness strong; embedding/recognition off-main; O(n) recognition scan noted; no measurements. |
| 9. Build / reproducibility | **8** | Pinned versions, config-cache, version catalog, schemas committed. `assembleDebug`, `testDebugUnitTest` and `lintDebug` all green (lint: version-update notices only, no errors). |

**Overall Architecture Score: 8/10** — a stabilization pass closed the
build/reachability/DI gaps and the speech/conversation milestones shipped a
streaming STT engine, a real session coordinator, and the conversation
artifact; the memory pipeline, onboarding, settings, and recognition score
persistence are now complete; the sync domain is transport-independent and
ready for any backend. The tree compiles, 13 of 15 screens are real UI,
all implemented engines are injectable, and dead placeholders are gone. Still
dragged down by 2 remaining stub screens and orphaned image file lifecycle.

> Rationale: The architecture shape is strong (typed contracts, migration
> discipline, off-thread AI, defensive recognition, encrypted DB, pragmatic
> design system). It is dragged down by: (a) 2 remaining stub screens
> (Reminders, Emergency), (b) tests concentrated in AI/conversation cores
> with limited Room/UI coverage, (c) orphaned image files pending
> FileStorageManager migration, (d) reminders that are created but never
> notify.

---

## 12. Recommendations

### Critical
1. **Verify recognition E2E on device** — register a person across 5 angles, run
   "Who Is This?" for a known face (expect matched person + confidence + angle)
   and for a stranger (expect "Unknown person" and a persisted
   `UnknownPersonEntity`). The pipeline builds and is reachable but has never been
   exercised on hardware.
2. **Implement the Reminders and Emergency screens** — these are the only
   remaining placeholder stubs. Reminders should read from
   `ReminderRepository.observeAll()`; Emergency should show caregiver contact
   info from `PersonRepository`.
3. **Migrate the file lifecycle to `FileStorageManager`** — deleting a person and
   wizard "Retake" remove DB rows but leave `.jpg`s in
   `filesDir/face_captures/{personId}`; `recognition_captures/` snapshots also
   accumulate. Use the new abstraction (`createCaptureImage`, `createRecognitionImage`,
   `deleteCapturesFor`, `delete`) at those call sites so files and DB rows stay in
   sync.

### Important
- **Add real automated tests**, at minimum:
  - `FaceCaptureValidator` (no/multiple/small/rotated/landmark-less rejections).
  - `FaceRegistrationViewModel` resume/retake state transitions.
  - `MIGRATION_1_2` run against a v1 database (verify `face_captures` created, data
    preserved).
  - Room + DAO instrumentation tests for FK CASCADE behaviour.
- ~~**Invoke the memory pipeline from a real consumer~~** **Resolved**: Task 5.1
  wired `ConversationCaptureViewModel` → `ConversationMemoryProcessor` →
  pipeline → Room, and Task 5.8 made that hand-off durable.
- **Implement a sync transport** — the transport-independent sync domain
  (`core/sync`) is complete and tested; a `SyncTransport` implementation
  (Firebase Realtime Database, Firestore, or P2P) is needed to make sync
  operational.
- **Tighten backup** — set `android:allowBackup="false"`, or add an exclusion list
  (`face_captures/`, `recognition_captures/`, `gemma_model.gguf`, `vosk-model/`,
  embeddings, `memory_assistant.db`) so user PII is not uploaded.

### Nice to have
- Add accessibility semantics to the camera/recognition `Canvas` overlays
  (`contentDescription` per face region).
- Show real photos in the wizard preview instead of "Image" placeholder tiles.
- Provide explicit model-packaging docs for `face_embedding.tflite`,
  `gemma_model.gguf`, and `vosk-model-en-us`.
- Consider a vector index / ANN for the 512-dim embeddings rather than an O(n)
  full scan as the gallery grows.
- Surface camera frame-analysis errors via snackbar (currently `onError = { }`
  in `CameraViewModel.kt:68`).

---

## 13. Suggested Next Milestones

**Milestone 0 (stabilization) — DONE**
- Fixed the recognition compile error (`ResultKind.UNKNOWN → ERROR`), the Hilt
  `Float` threshold binding (`@Named` provider in `AiModule`), and Home→People
  navigation ("Family & Friends"); removed the throwing placeholder engines and
  unused UI components; introduced the `FileStorageManager` abstraction.
  `assembleDebug` / `testDebugUnitTest` / `lintDebug` are all green.
- **Remaining milestone-0 scope:** on-device pass of People create → 5-angle
  registration → "Who Is This?" known vs unknown → confirmed `unknown_people`
  row; migrate file lifecycle to `FileStorageManager`; add the first real tests.

**Milestone 1 — Memory creation**
- **Tasks 4.1–4.5 done** (summarization, keyword extraction, memory builder,
  `MemoryMapper`/`MemoryRepository` persistence, search) and **Task 4.6 done**
  (repeated-question detection).
- **Task 4.7 adds the orchestrator:** `core/memory/pipeline/` — a suspend,
  injectable `ConversationMemoryPipeline` that turns a `ConversationArtifact`
  into a persisted memory (summarize → extract → build → `MemoryMapper.toEntity()`
  → `repository.insert()`), with per-stage typed failures and unchanged
  cancellation. Engine-level; feature commit `5c68aeb`.
- **Task 5.1 closes the consumer gap:** the conversation feature collects
  `ConversationController.artifacts` and pushes each artifact through a thin
  patient-safe `ConversationMemoryProcessor` into the pipeline (default
  `MemoryBuildMetadata()`, snackbar-only success/stage-safe messages), and Home
  replaces its sample memory sections with Room reads via
  `MemoryRepository.observeAll()` + `HomeMemoryMapper`. Feature commit
  `ae69b4a`; the next-reminder card remains the last sample on Home (reminders
  are Milestone 2).

**Milestone 2 — Operational household & reminders**
- Implement `ReminderEngine`, wire scheduling/notification; `reminders` table
  read/write from Home. Caregiver pairing (`pair_configs`) + minimal `SyncEngine`.
- **Reminder creation is now done (Task 5.11, feature commit `f147ef4`);**
  scheduling/notification is explicitly **out of scope** for the deterministic
  engine (see `docs/reminder_extraction.md`). Read/write of the `reminders`
  table is live (Task 5.4 read card + Task 5.11 write path).

**Milestone 3 — Caregiver review + hardening**
- Read path for `unknown_people` + caregiver review flow (`caregiverStatus`,
  `caregiverLabel`), full `SyncEngine`, conflict resolution, plus security
  hardening (backup rules, encryption-at-rest, image-file lifecycle).
- **Task 5.6 — Approved Unknown Person → People promotion (feature commit
  `9e44eb6`):** `feature/unknownPeople` gained an Approved section and "Save as
  Person". `UnknownPeoplePromotionViewModel` delegates to the JVM-testable
  `UnknownPersonPromoter` (only the four existing repository contracts), which
  guards against case-insensitive duplicate names via a new query-only
  `PersonDao.getByName(... COLLATE NOCASE ...)` behind
  `PersonRepository.getPersonByName`, maps the approved row through the pure
  `UnknownPersonPromotionMapper` into `PersonEntity` + `FaceEmbeddingEntity`
  (embedding reused verbatim, synthesized FRONT angle) + `FaceCaptureEntity`,
  and deletes the unknown row only after all three inserts (see
  `docs/unknown_person_promotion.md`). No schema, migration, dependency or
  navigation change; snackbar-only safe messages; cancellation rethrown.
  See `docs/unknown_person_promotion.md`.
- **Task 5.8 — Conversation artifact durability (feature commit `78a27b8`):** every finalized `ConversationArtifact` is now staged durably
  (JSON in `filesDir/conversation_artifact_staging`) **before** any processing,
  so a destroyed capture ViewModel or process death can no longer discard a
  completed conversation. `feature/conversation/durability/` adds the
  `ConversationArtifactDurabilityStore` contract (+
  `FileConversationArtifactDurabilityStore`: temp-file + rename writes,
  malformed files skipped, unsafe ids rejected) and the
  `ConversationArtifactDurabilityCoordinator`/`ConversationArtifactProcessor`
  app-lived worker — started from `MemoryAssistantApplication.onCreate`,
  startup replay, in-process `conversationId` dedup, ≤ 3 retries with backoff,
  staged copy deleted only after the pinned `"Memory saved"` success string,
  `CancellationException` never swallowed. `ConversationController` submits
  artifacts through the coordinator (its `artifacts` flow is removed) and
  `ConversationCaptureViewModel` observes the coordinator's `status` side
  channel. No schema, migration, dependency or navigation change; exactly-once
  is intentionally not claimed (crash between insert and staged-delete yields a
   duplicate memory on replay). See `docs/conversation_artifact_durability.md`.
- **Task 5.11 — Conversation-derived reminder creation (feature commit
  `f147ef4`):** the Task 5.8 durability worker now asks a deterministic
  `core/memory/reminder/ReminderEngine` (`DeterministicReminderEngine`,
  bound in `MemoryModule`) after every successful memory persistence, maps the
  typed result through `ReminderMapper.toEntity(draft, conversationId)` and
  inserts it via `ReminderRepository` — best-effort, non-fatal, and guarded
  against duplicates with a deterministic UUID keyed on conversation + scheduled
  time + title (no schema change). Relative-day references and unresolvable
  times are rejected; only explicit absolute times (`a.m./p.m.`, 24 h, ISO
  dates) create reminders. `CancellationException` rethrows unchanged and leaves
  the staged artifact intact; any other failure is reported through an
  `onReminderError` seam and never fails the durable artifact. See
  `docs/reminder_extraction.md`.

---

## Appendix: git history (evidence of progress)

```
be9fccb Task 8.9: OnboardingViewModel error handling
0e94c41 Task 8.8: SplashViewModel error handling
3d3bb57 Task 8.7: PeopleViewModel error handling
5800ee1 Task 8.6: FaceRegistrationViewModel.onRetake() error handling
6ca8d23 Task 8.5: PersonDetailViewModel error handling
1163dd6 Task 8.4: EditPersonViewModel error handling
dc7f584 Task 8.3: RegisterPersonViewModel error handling
8362240 Task 8.2: HomeViewModel error handling
16a43a6 Task 8.1: Remove Boilerplate Test Files
be3e7da Task 7.3: Defer Person Rejected Status to Phase 8 (documentation only)
c137aea Task 7.2: Recognition Score Persistence
0d94770 Task 6.10: Pure EmbeddingMatcher with Equivalence Tests
5df3eb1 Task 6.9: Caregiver Sync Domain (No Fake Sync)
9009861 Task 6.8: Room Database Encryption at Rest
a46cb77 Task 6.7: Cosmetic Cleanup PeopleScreen FAB and CaptureStep
0bdce54 Task 6.6: Wizard Resume/Retake Reducer
2afa83f Task 6.5: Remove Dead Legacy core/ai Surface
43125c8 Task 6.4: Settings Persistence and First-Launch Onboarding Gating
c6fb759 Task 6.3: Encryption at Rest, Image Files Only
d15acbc Task 5.33: Face Model Loader filesDir-first Resolution
d936168 Task 5.32: Model Packaging Documentation
c9d1d12 Task 5.31: Wizard Preview Real Photos
0fb5140 Task 5.30: Recognition Engine Error-Path Tests
012b38c Task 5.28: FaceCaptureValidator tests
c0f855a Task 5.27: Hardening (data protection, camera failures, overlay semantics)
206840e Task 5.26: Onboarding Screen
d09bf40 Task 5.25: Manual Reminder Creation
2dc3e5e Task 5.24: Storage Management Screen
5a9e2b5 Task 5.23: File Image Lifecycle Cleanup
52db99d Task 5.22: Memory Detail and Browse
e887505 Task 5.21: Repeated-Question Context
f1823f8 Task 5.20: Start Conversation from Person Detail
54b675b Task 5.19: Emergency Caregiver Contact Actions
a2bc16d Task 5.18: Reminder Patient Response
b39d2c7 Task 5.17: Repeated Question Tracking
9c1c30c Task 5.16: Reminder Deletion
5906961 Task 5.15: Reminder Completion
dda3765 Task 5.14: Caregiver Contact Setup
0d9d725 Task 5.13: Reminder Scheduling and Notifications
255b40d Task 5.12: Patient Emergency Screen
f147ef4 Task 5.11: Reminder Extraction and Persistence
b61610b Documentation: Fix audit HEAD and appendix hashes for Task 5.10
5af4c7e Task 5.10: Model Provisioning
78a27b8 Task 5.8: Conversation Artifact Durability
9e44eb6 Task 5.6: Approved Unknown Person Promotion
eafcd85 Task 5.5: Caregiver Review of Unknown People
27ef926 Task 5.4: Patient Reminders
d96a268 Task 5.3: Conversation Person Resolution
dd02432 Task 5.2: Patient Memory Search UI
ae69b4a Task 5.1: Patient Conversation → Memory End-to-End Integration
5c68aeb Task 4.7: Conversation → Memory Pipeline
c85d1fd Task 4.6: Repeated Question Detection
c2d66da Milestone 4 - Task 4.5: Memory Search
a39f4ca Milestone 4 - Task 4.4: Memory Repository persistence
f5635a4 Milestone 4 - Task 4.3: Memory Builder
885f2f9 Milestone 4 - Task 4.2: Keyword Extraction Engine
3b759b7 Milestone 4 - Task 4.1: Summarization Engine
acc1ef2 Documentation: Fix audit HEAD and appendix hashes for Task 3.4
2a64c04 Milestone 3 - Task 3.4: Conversation Artifact
8870fba Documentation: Fix audit HEAD and appendix hashes for Task 3.3
7344ba9 Milestone 3 - Task 3.3: Conversation Session
e05c9b7 Milestone 3 - Task 3.2: Vosk Speech Recognition Engine
f44db13 Milestone 3 - Task 3.1: Audio Capture Foundation
ae0a59a Milestone 2 - Task 2.6: Recognition Engine
9f8c939 Milestone 2 - Task 2.5: Cosine Similarity Engine
7250f57 Milestone 2 - Task 2.4: Face Embedding pipeline
0da5066 Documentation: Fix audit HEAD and appendix hashes for Task 2.3
9b80d3f Milestone 2 - Task 2.3: Face Cropper
f5ba039 Milestone 2 - Task 2.2: Production ML Kit face detection
ad158ab Stabilization Sprint: Build, DI, navigation and architecture cleanup
cdcff1d Task 1.4/2.6: People Room CRUD + face registration pipeline
ec62282 Documentation: Project audit with current-state assessment
7874c7b Documentation: Architecture and system design
35dbb21 Task 3.1: Gemma local LLM summarization pipeline
965d4eb Task 2.5: Vosk speech recognition pipeline
34a386e Task 2.4: FaceNet embedding pipeline
4cc9179 Task 2.3: Real image capture + saving
285a2b4 Milestone 2 - Task 2.2: ML Kit face detection
...
```

> Audit methodology note: this audit was regenerated against the Task 7.3
> deferral commit and re-verified with
> `.\gradlew.bat :app:assembleDebug`,
> `:app:testDebugUnitTest`, `:app:compileDebugAndroidTestKotlin`, and
> `:app:lintDebug` (all `BUILD SUCCESSFUL`; 609 unit tests pass, 0 failures;
> lint reports version-update notices only).
