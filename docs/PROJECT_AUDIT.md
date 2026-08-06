# SmritiLens (RElens) — Project Audit

> **Audit type:** Current state only — no code, Gradle, or dependency changes are proposed here.
> **Scope:** All statements are based on the current source of the `app` module at HEAD `7874c7b`. Items that are not implemented are called out as incomplete explicitly; **no planned feature is described as implemented unless it exists in code today.**
> **Repository:** single-module Android app `app/` (namespace `com.smritilens.re_lens`).

---

## 1. Executive Summary

SmritiLens is a single-module Compose app intended to help a person with memory
loss recognize people, replay positive moments, and stay connected to a
caregiver, using **on-device AI** (face recognition, speech-to-text,
summarization).

Today the product is at an **early integration stage.** The *skeletons* of a
Clean Architecture are real and unusually well-scaffolded: type-safe
Navigation-Compose routing, a Hilt DI graph, a Room database (v2, 8 tables,
schema exported + migration), a reusable Compose design system, and a
contract-first `core/ai` layer. Three *real* on-device AI pipelines are
implemented and verified against their model APIs:

- **FaceNet embedding** (TensorFlow Lite interpreter) — `core/ai/impl`
- **Vosk speech-to-text** (16 kHz mono PCM + optional WAV header strip) — `core/ai/impl`
- **Gemma summarization** (MediaPipe `LlmInference`) — `core/ai/impl`

However, the working product layer is **thin and mostly placeholder**:

- 6 of the 14 destinations are literal one-line stubs (`"X Screen"`).
- Home dashboard and People screens render, but are driven by **hardcoded sample data**, not Room.
- **Most of the real AI engines are NOT wired into any screen or ViewModel** — they exist but are unconsumed.
- **Neither of the four core product flows (conversation, recognition, memory, caregiver sync) is fully E2E complete.**

The result: a *spine* that is architecturally sound but a *body* that is largely
unbuilt. Effort so far has been front-loaded into infrastructure (persistence,
AI contracts/engines, design system, DI) rather than into end-to-end feature
completion. This is the central finding of the audit.

**Top 3 risks:**
1. **Unconsumed AI + data layer** — the highest-value code (embeddings, STT,
   LLM, Room DAOs) is not reachable from the UI, so none of it ships today.
2. **Sample-data screens presented as real** — Home and People look functional,
   but nothing persisted; this can be mistaken for a complete feature.
3. **Security posture** — `allowBackup="true"` with backup rules and no
   `INTERNET` permission mean personal data (photos, embeddings, conversation
   summaries, caregiver pairing) is backed up wholesale today.

---

## 2. Folder Structure

Single-module `app` with a conventional Clean Architecture layout.

| Directory | Responsibility | Notes |
| --------- | -------------- | ----- |
| `<root>` / `MainActivity.kt`, `MemoryAssistantApp.kt`, `MemoryAssistantApplication.kt` | Edge-to-edge app entry, theme, NavHost, `@HiltAndroidApp` | Minimal; Splash is start destination |
| `navigation/` | `AppNavHost`, `NavRoutes` (type-safe `@Serializable` routes) | All 14 feature routes registered |
| `feature/splash` | Splash → Home after 2 s (`Constants.SPLASH_DURATION_MS`) | Real timer state machine |
| `feature/onboarding` | Onboarding | **Placeholder** |
| `feature/home` | Dashboard, clock loop, sample data | UI real, data **sample** |
| `feature/people` | People list / detail / register / edit | UI real, data **sample** |
| `feature/faceRegistration` | Face-capture wizard state machine | Real state machine; **no DB writes** |
| `feature/camera` | CameraX preview, ML Kit detection, capture | **Most complete feature** |
| `feature/conversation` | Conversation capture & UI | **Placeholder** |
| `feature/memory` | Memory search & UI | **Placeholder** |
| `feature/reminders` | Reminders UI | **Placeholder** |
| `feature/emergency` | Emergency UI | **Placeholder** |
| `feature/settings` | Settings/pairing UI | **Placeholder** |
| `core/ai/contracts` | `FaceEmbeddingEngine`, `FaceRecognitionEngine`, `SpeechRecognitionEngine`, `SummarizationEngine`, `KeywordExtractionEngine`, `MemorySearchEngine`, `ReminderEngine`, `SyncEngine` | Contracts only |
| `core/ai/impl` | Real TFLite / Vosk / Gemma pipelines + model loaders | Real, **unconsumed** |
| `core/ai/placeholder` | `Placeholder*` engines throwing `UnsupportedOperationException` | **Stubs** |
| `core/ai/models`, `core/ai/exceptions` | AI result/error DTOs | Typed error hierarchy |
| `core/common` | `OperationResult`, `Constants` | Utility |
| `core/model` | Shared enums: `CaptureAngle`, `SourceType`, `ReminderStatus`, `CaregiverStatus`, `PatientResponse`, `RepeatRule` | — |
| `core/ui/components` | `AppScaffold`, buttons, cards, `LoadingIndicator`, `EmptyState`, dialogs | Design system |
| `core/ui/theme` | Color, Type, Spacing, Elevation, Corner, Size, Animation, Accessibility, `TypographyExtensions` | Design system |
| `data/local/entity` | 8 Room entities | v2 |
| `data/local/dao` | 8 DAOs | — |
| `data/local/converter` | `FloatArrayConverter`, `LocalDateTimeConverter`, `StringListConverter` | — |
| `data/local/database` | `MemoryAssistantDatabase` (v2) | `memory_assistant.db` |
| `data/repository` | 8 repository impls | — |
| `domain/repository` | 8 repository interfaces | — |
| `di` | `AiModule`, `CameraModule`, `DatabaseModule` | Hilt wiring |

**Unused-path risk:** the `data/*` + `domain/*` layers and most of `core/ai` are
fully written but **never referenced by any `feature/*` file** (see Feature
Audit).

---

## 3. Feature Audit

Status rubric: **Not Started** (absent / throws), **Skeleton** (structure but no
behavior), **Partial** (works but incomplete / sample data / unconsumed),
**Complete** (fully wired, persisted, usable).

| # | Feature | Status | Why (evidence) |
| - | ------- | ------ | -------------- |
| 1 | **Splash / App entry** | **Partial** | `SplashViewModel` delays 2 s → `NavigateToHome`; `AppNavHost` pops to Home. Works. But no session/onboarding gate — goes straight Home. |
| 2 | **Onboarding** | **Not Started** | `OnboardingScreen` = `Text("Onboarding Screen")`; `OnboardingViewModel` has an empty `Ready` state. No content. |
| 3 | **Patient dashboard (Home)** | **Partial** | Real dashboard UI (clock loop, greeting, orientation, memory cards, quick actions). **All data is `SAMPLE_POSITIVE_MEMORY` / `SAMPLE_NEXT_REMINDER` / `SAMPLE_TODAYS_MEMORIES` hardcoded in `HomeViewModel`. No Room read. no edit. Add/Remove not backed.** |
| 4 | **People management** | **Partial** | Real list/detail/register/edit/delete UI + validation. **Everything is `SAMPLE_PEOPLE` in `Person.kt`; `PeopleViewModel`, `PersonDetailViewModel`, `RegisterPersonViewModel`, `EditPersonViewModel` never touch `PersonRepository` or Room. Nothing persisted.** |
| 5 | **Face registration wizard** | **Partial** | Real state machine (steps Capture/Preview, back/next/retake) in `FaceRegistrationUiState.kt` + `FaceRegistrationViewModel`. **Does not write any `PersonEntity`, `FaceCaptureEntity` or `FaceEmbeddingEntity`.** Progress is derived from step counters, not persisted capture records; steps map to the `FaceCaptureStep` enum (FRONT/LEFT/RIGHT/UP/DOWN). |
| 6 | **Camera capture + face detect** | **Complete (solo)** | Most complete. CameraX preview bind, ML Kit `FaceDetector` (FAST + ALL landmarks), head-pose Euler angles, bounding boxes, permission gate, `STRATEGY_KEEP_ONLY_LATEST`, `Mutex`-serialized per-frame detect, `ImageProxy` always closed. Real photo → file → `FaceCaptureEntity` insert via `FaceCaptureRepository`. **This is the only screen that persists real data.** |
| 7 | **Face embedding / recognition** | **Partial (AI) / Not-wired** | `TFLiteFaceEmbeddingEngine` (FaceNet 512-dim) yields `FaceEmbeddingResult`. **`FaceRecognitionEngine` (`recognize`) only exists as `PlaceholderFaceRecognitionEngine`, throwing `UnsupportedOperationException`; recognition is NOT wired to the camera screen; embeddings are NOT inserted into Room by any ViewModel.** |
| 8 | **Conversation** | **Not Started (UI) / Partial (AI)** | `ConversationScreen` = stub; `ConversationViewModel` = `Ready`. **Vosk `SpeechRecognitionEngine` (impl) exists but consumed nowhere; Gemma `SummarizationEngine` exists but consumed nowhere.** |
| 9 | **Memory management & search** | **Not Started (consumer)** | `MemoryScreen` = stub. `MemorySearchEngine` only `PlaceholderMemorySearchEngine` (throws). `MemoryRepository` unused. |
| 10 | **Reminders** | **Not Started** | `RemindersScreen` = stub; `RemindersViewModel` = `Ready`. AI `ReminderEngine` contract exists but **no impl** (only contract). |
| 11 | **Emergency** | **Not Started** | `EmergencyScreen` = stub; `EmergencyViewModel` = `Ready`. No count/action. |
| 12 | **Settings / caregiver pairing** | **Not Started** | `SettingsScreen` = stub. `PairConfigRepository` + `PairConfigEntity` exist but unconsumed. `SyncEngine` contract only (no impl). |
| 13 | **Unknown-person + caregiver review + sync** | **Not Started** | `QuestionLogDao`, `UnknownPersonDao`, `PairConfigDao` exist but unused. `SyncEngine` = contract only. |

**Completeness note (brutal accuracy):** The 3 real AI engines + Room are
technically "implemented" but are **unconsumed. Until a ViewModel calls them and
a user can exercise the flow on device, they do not count as shipped features.**

---

## 4. Database Audit — (Room v2, `memory_assistant.db`)

### 4.1 Schema

| Table | Entity | PK | FKs / indexes | Consumes by a screen? |
| ----- | ------ | -- | ------------- | --------------------- |
| `people` | `PersonEntity` | `personId` | — | ✗ no screen writes/reads |
| `face_embeddings` | `FaceEmbeddingEntity` | `embeddingId` | `personId → people ON DELETE CASCADE` idx | ✗ |
| `face_captures` | `FaceCaptureEntity` | `captureId` | `personId → people CASCADE` idx | ✓ Camera writes (INSERT only) |
| `memories` | `MemoryEntity` | `memoryId` | `personId → people CASCADE` idx | ✗ |
| `reminders` | `ReminderEntity` | `reminderId` | — | ✗ |
| `unknown_people` | `UnknownPersonEntity` | `unknownPersonId` | — | ✗ |
| `question_logs` | `QuestionLogEntity` | `questionId` | `matchedMemoryId → memories SET_NULL` idx | ✗ |
| `pair_configs` | `PairConfigEntity` | `pairToken` | — | ✗ |

### 4.2 Schema design quality
- ✅ **Versioned** at v2 with `exportSchema = true`.
- ✅ **Explicit migration**: `MIGRATION_1_2` (`CREATE TABLE face_captures`, index) registered via `Room.databaseBuilder().addMigrations`.
- ✅ **Schema artifacts committed**: `app/schemas/1.json`, `2.json`.
- ✅ **Type converters**: `LocalDateTime` (ISO_LOCAL_DATE_TIME), `FloatArray`↔`ByteArray` (big-endian 4-byte floats), `List<String>` (kotlinx JSON). All used.
- ✅ **FKs with sensible referential actions** (CASCADE / SET_NULL).
- ⚠️ **Weaknesses:**
  - **7 of 8 tables are write-unreachable** — writes persist `face_captures` only.
  - `FloatArray` stored as a raw `ByteArray` blob — fine for fixed-size (512) embeddings, but no vector index; recognition lookup will be an O(n) scan over all `face_embeddings`.
  - No DB-level privacy: embeddings, memories, and summaries stored **plaintext** inside a **backup-enabled** app (`allowBackup=true`, no backup rules exclusions).
  - No journal/record of `updatedAt` on `ReminderEntity`; reminders have no `scheduledAt` vs `reminderTime` distinction (single `reminderTime`).
  - `PersonEntity.highestConfidenceScore`/`isApprovedByCaregiver` exist but nothing updates them.

---

## 5. AI Architecture Audit

### 5.1 Contracts (interfaces in `core/ai/contracts`)

| Engine | Contract method(s) | Implementation today |
| ------ | ------------------ | -------------------- |
| `FaceEmbeddingEngine` | `generateEmbedding(snapshotPath)` → `FaceEmbeddingResult` | ✅ `TFLiteFaceEmbeddingEngine` (real) — **unconsumed** |
| `FaceRecognitionEngine` | `generateEmbedding`, `recognize()` → `RecognitionResult` | ✗ only `PlaceholderFaceRecognitionEngine` (throws) |
| `SpeechRecognitionEngine` | `recognizeSpeech(audioFilePath)` → `SpeechTranscript` | ✅ `VoskSpeechRecognitionEngine` (real) — **unconsumed** |
| `SummarizationEngine` | `summarize(transcript)` → `ConversationSummary` | ✅ `GemmaSummarizationEngine` (real) — **unconsumed** |
| `KeywordExtractionEngine` | `extractKeywords(text)` → `[ExtractedKeyword]` | ✗ only `PlaceholderKeywordExtractionEngine` (throws) |
| `MemorySearchEngine` | `search(query)` → `[MemorySearchResult]` | ✗ only `PlaceholderMemorySearchEngine` (throws) |
| `ReminderEngine` | `extractReminder(transcript)` → `ReminderResult` | ✗ **no impl at all** (contract only) |
| `SyncEngine` | `sync` patient/caregiver → `SyncResult` | ✗ **no impl at all** (contract only) |

### 5.2 Real engines (impl)
- **FaceNet embedding** (`TFLiteFaceEmbeddingEngine` → `FaceEmbeddingGenerator` → `FacePreprocessor` + `FaceModelLoader`): center-crop→160×160, normalize to [-1,1], run 512-dim FaceNet. Model optional (`face_embedding.tflite` in assets). Returns `ModelNotAvailableError` if missing; **no fabrication.** Runs on `Dispatchers.Default`.
- **Vosk speech-to-text** (`VoskSpeechRecognitionEngine` + `SpeechModelLoader`): 16 kHz mono PCM, chunked (8 KB), RIFF header strip, `@extractText(finalResult)`; model from `assets/vosk-model-en-us` or `filesDir/vosk-model`. **unconsumed.**
- **Gemma summarization** (`GemmaSummarizationEngine` + `GemmaModelLoader`): prompt → `LlmInference.generateResponse`, robust JSON extraction (escaped-string-aware brace scanner), `extractJsonObject` + `extractStringArray` regexes. Model `gemma_model.gguf` in assets. **unconsumed.**

### 5.3 Strengths
- Typed error model across the whole AI layer (`AIError`, `ModelNotAvailableError`, `ModelLoadError`, `SpeechRecognitionError`,
  `SummarizationError`, `RecognitionError`, `SearchError`, `SyncError`).
- Models are **optional at build time** — engines return typed "missing model" errors instead of crashing or hallucinating.
- Real model output asserted (no fake summaries/embeddings/transcripts by contract doc). ✅
- Verified against real vendor APIs (TFLite Interpreter, Vosk, MediaPipe `LlmInference`).

### 5.4 Weaknesses
- **Orphan layer:** none of the three real engines is bound into any screen, ViewModel, or use case. `AiModule` binds the interfaces, but the app never calls them.
- **Recognition is an interface with no implementation** — the core "Who is this?" flow (contract semantics) does not exist beyond generation.
- **Keyword-extraction, memory-search, reminder-extraction, sync are interface-only or stub** — these four engines are unimplemented.
- Cross-cutting pattern: real engines + `placeholder` engine coexist, so the "AI complete" impression is misleading.

---

## 6. UI Audit

### 6.1 Design system
- **Real and consistent:** `core/ui/theme` (Color, Type + `cardTitle()`/`cardBody()`
  extension typography, Spacing, Elevation, CornerRadius, Size, AnimationDurations,
  Accessibility) + `core/ui/components` (AppScaffold/TopBar, buttons `Primary/Secondary/Danger/ExtendedFAB`, cards `MemoryCard`/`ReminderCard`/`PositiveMemoryCard`/`OrientationCard`/`InfoCard`/`CaptureAngleCard`, `EmptyState`, `LoadingIndicator`, `SectionHeader`, `QuickActionButton`, `EmergencyButton`, `ConfirmationDialog`, `LargeClock`, `CaregiverStatusBadge`).
- **Material 3**, dynamic color + dark theme across the board.
- **Accessibility:** `Accessibility.kt` tokens exist; text scaling/`contentDescription` reviewed on Home/key screens — **mostly missing** on camera overlay (Canvas boxes have no semantics).
- **Typography extension functions** used to keep card type styles consistent.

### 6.2 Actual screens vs skeleton
- **Realizable & productive:** Home dashboard, CameraPreview (real-time `FaceOverlay` + status panel), People list/detail, PersonForm, FaceRegistration wizard.
- **Placeholder (`"X Screen"`):** Onboarding, Conversation, Memory, Reminders, Emergency, Settings — **6 of the 14 destinations** are stubs. Registry of real vs stub below:

| Screen | Real UI | Data-driven | Notes |
| ---- | ------- | ------------ | ---- |
| Splash | run to Home | ✓ timer | |
| Onboarding | ✗ stub | ✗ | |
| Home | ✓ dashboard | sample |
| PeopleList | ✓ | sample |
| PersonDetail | ✓ | sample |
| RegisterPerson | ✓ | none (Save just asserts) |
| EditPerson | ✓ | sample |
| FaceRegistration wizard | ✓ | no write |
| CameraPreview | ✓ | **real Room write** |
| Conversation | ✗ stub | ✗ |
| Memory | ✗ stub | ✗ |
| Reminders | ✗ stub | ✗ |
| Emergency | ✗ stub | ✗ |
| Settings | ✗ stub | ✗ |

---

## 7. UI Placeholders (expanded detail)

(Placeholder strings are exactly `Text("... Screen")` in each file.)

### 7.1 Placeholders list
| File | Content |
|------|--------|
| `feature/onboarding/OnboardingScreen.kt` | `Text("Onboarding Screen")` |
| `feature/conversation/ConversationScreen.kt` | `Text("Conversation Screen")` |
| `feature/memory/MemoryScreen.kt` | `Text("Memory Screen")` |
| `feature/reminders/RemindersScreen.kt` | `Text("Reminders Screen")` |
| `feature/emergency/EmergencyScreen.kt` | `Text("Emergency Screen")` |
| `feature/settings/SettingsScreen.kt` | `Text("Settings Screen")` |

### 7.2 Deficiencies
- No loading/error/empty states on Home dashboard (single `Dashboard` branch; `Loading` is dead because clock loop always emits Dashboard).
- Camera `onError = { }` swallows capture/detection failures.
- Face-overlay `Canvas` boxes have no `contentDescription`/accessibility semantics.
- Register/Edit single global `isSubmitted` flag — no per-field submit state.

---

## 8. Technical Debt

| Debt | Severity | Where |
|------|----------|-------|
| **Sample-data masquerading as real.** `SAMPLE_PEOPLE` + Home sample drives the People/Home feature | High | `feature/people/Person.kt`, `feature/home/HomeViewModel.kt` |
| **AI layer orphaned** — 3 real engines unbound from any ViewModel | High | `di/AiModule`, `feature/*` |
| **Recognition, keyword-extraction, memory-search, reminder-extraction, sync: no real impl** (4 are interface/stub only) | High | `core/ai/contracts`, `core/ai/placeholder` |
| **7/8 tables are write-only** — data layer is wired only for WRITE, no read path | Medium | `data/` |
| **No tests** beyond the stock 2 | Medium | `src/test`, `src/androidTest` |
| Dual engine sets (`impl` + `placeholder`) both present increases confusion | Low | `core/ai` |
| `CameraPreviewScreen` uses `onError = { }` which swallows capture/detection failures | Low | `feature/camera/CameraPreviewScreen.kt` |
| `PeopleScreen` FAB passes an empty `icon = {}` lambda | Cosmetic | `feature/people/PeopleScreen.kt` |

---

## 9. Security Audit

| Item | Finding |
|------|---------|
| Permissions (manifest) | Only `android.permission.CAMERA`; camera feature declared `required=false`. **No `INTERNET`** → good for data privacy for the wearable/on-device model approach. |
| `allowBackup` | `android:allowBackup="true"` with backup/`dataExtractionRules` — **no exclusions** for images/face embeddings/memories/pair config. Sensitive on-device data is backed up/restored without encryption, which conflicts with privacy expectations. |
| Data-at-rest | Room data stored **plaintext** in app-private DB; face images stored as raw `.jpg` in app files dir. No FDE/encryption abstraction. |
| In-transit | No networking code at all (no HTTP libs) — no attack surface today. |
| Model assets | Bundled/provided model files live in files/assets; `allowBackup` will include the downloaded model too. |
| Permission model | Camera only; runtime gate via `ActivityResultContracts.RequestPermission` implemented in `CameraPreviewScreen`. |
| `PairConfigEntity` (caregiver phone/name) | Not written/used anywhere. When sync is built, must gate access (no auth, no encryption). |

---

## 10. Performance Audit

| Area | Finding |
|------|---------|
| Camera preprocessing | `STRATEGY_KEEP_ONLY_LATEST` + `Mutex` serialization: good, prevents backlog. |
| ML Kit faces | Runs on ML Kit background threads; `suspendCancellable` wraps task — main thread clear. |
| Image frame closure | `FrameAnalyzer` always closes `ImageProxy` in `finally` and on cancellation — no leak. ✅ |
| Model size | On-device models are optional at build time so the APK stays small; models load lazily. Startup (`SplashViewModel`) loads nothing heavy. |
| Embedding inference | `Dispatchers.Default`, blocking `interpreter.run`, one at a time. 5-angle registration → 5 inferences. Acceptable, but unthrottled. |
| Summarization | Blocking Gemma on `Dispatchers.Default`; heavy but off the main thread. |
| Home clock loop | `HomeViewModel` `while(true) { delay(60_000) }` — lightweight, and cancelled when the ViewModel is cleared. |
| Big-picture | AI and DB are the slow parts; not yet end-user-visible. No profiling/benchmarks. |

---

## 11. Architecture Score (1–10, × 9 dimensions)

| Dimension | Score | Rationale |
|-----------|:---:|-----------|
| 1. Clean layering (feature / domain / data / core / di) | **7** | Structure is exemplary; but `feature/people` bypasses `domain/repository` with sample data, so layering exists on paper, not in data flow. |
| 2. Consistency / conventions | **7** | Consistent naming, KDoc, sealed UI-state, per-feature pattern; but engine placeholders + impls coexist, which adds confusion. | 
| 3. Persistence / migration maturity | **6** | v2 schema, migrations, converters, schemas exported — strong. But 7/8 tables unused → read paths missing. |
| 4. AI / on-device ML | **5** | 3 real, typed, no-fabrication engines — competently done. But 5 of 8 capabilities unimplemented (recognition, keyword, search-, reminder-, sync) and the 3 that exist are **unconsumed**. |
| 5. UI / design system | **6** | Excellent design system + real Home/Camera/People. But >half the screens are stub text. |
| 6. Test coverage | **1** | Only stock `ExampleUnitTest` (`2+2`) and `ExampleInstrumentedTest` (package name). **No feature/unit/integration tests.** |
| 7. Security / privacy | **5** | No INTERNET is great; but backup-enabled plaintext DB with no exclusion list. |
| 8. Performance | **6** | Camera threading + ImageProxy correctness are strong; AI/DB heavy but off-main; no measurements. |
| 9. Build / reproducibility | **8** | Pinned versions, config-cache on, version catalog, schemas committed, lint clean (0 errors). `.idea/` untracked (not committed). |

**Overall Architecture Score: 6/10** — strong foundation, weak productization; the gap is wiring.

> Rationale for the score: The architecture *shape* is genuinely above-average
> (typed contracts, migration discipline, off-thread AI, real pragmatic
> design). It is dragged down by: (a) an unconsumed data + AI layer, (b) a
> project half-real / half-stub, (c) zero meaningful tests.

---

## 12. Recommendations

### Critical
1. **Wire the real AI + Room into actual feature flows.** Pick the smallest E2E:
   Camera capture → embedding → persist (write `face_embeddings`) → "Who is
   this?" recognition → Unknown → caregiver prompt. This removes the max risk
   (orphan).
2. **Replace sample data in People/Home with Room sources.**
   `PeopleViewModel` should call `PeopleRepository.observePeople()`; `getAll`,
   `insert`, `update`, `delete` on `people`. Home should derive dashboard from
   `memories + reminders`, not constants.
3. **Stand up caregiver pairing / reminders skeleton only when they have
   real dependencies** (otherwise `pair_configs`, `SyncEngine`, `ReminderEngine`
   remain dead). Chase out the interface-only → real impl for
   `ReminderEngine` and `SyncEngine` or remove the contracts until needed.
4. **Implement recognition properly**: `FaceRecognitionEngine` real impl that
   compares a query embedding vs `face_embeddings` (L2/cosine), threshold, and
   writes UnknownPerson when below. This is the product's core promise.

### Important
- **Add real automated tests** — at least:
  - `FaceEmbeddingGenerator` (missing model → Error; present → 512-vector).
  - `FrameAnalyzer` closes `ImageProxy` on success/cancel/error.
  - `GemmaSummarizationEngine` JSON parsing (nested/escaped strings).
  - `VoskSpeechRecognitionEngine` RIFF-header strip + 16 kHz mono read.
  - `MIGRATION_1_2` run against a v1 database.
  - Room + DAO instrumentation tests for FK cascade behaviour.
- **Tighten backup** — set `android:allowBackup="false"`, or add a backup-rules
  exclude list (`face_captures/`, `gemma_model.gguf`, `vosk-model/`,
  embeddings) so user PII is not uploaded.
- **Add an error/concurrency strategy** for camera `onError` — surface it to the
  user instead of `{ }`.
- **Add accessibility semantics** to the camera `Canvas` overlay
  (`contentDescription` per face region).

### Nice to have
- Build out keyword extraction (`KeywordExtractionEngine`) + memory search
  (`MemorySearchEngine`) with real implementations.
- Add an onboarding flow (initially a static few panels + privacy note).
- Provide explicit model-packaging docs on placing `face_embedding.tflite`,
  `gemma_model.gguf`, and `vosk-model-en-us` for development builds.
- Consider a vector index / ANN (e.g. FAISS) for 512-dim embeddings rather than
  a full table scan.

---

## 13. Suggested Next Milestones

**Milestone 1 (recognition slice) — One true end-to-end slice ("recognize a person → yes/no")**
- Persist a real `person` on Register. Capture real angles → Camera then writes
  `face_captures` + runs the embedding (wire `FaceEmbeddingEngine`) → persists
  `face_embeddings`.
- Recognition screen ("Who is this?") binds the camera, takes one capture, runs
  embedding + `FaceRecognitionEngine`.
- Result: known face → matched `PersonEntity`; no match → `UnknownPerson` +
  "ask caregiver".
- Home then reads real people → a real dashboard.

**Milestone 2 — Memory creation**
- Implement `KeywordExtractionEngine` + `SummarizationEngine` into
  `Conversation` capture (Vosk→transcript→Gemma summary→keywords) → persist `memories`.
- Replace sample on Home with Room reads.

**Milestone 3 — Operational household & reminders**
- Implement `ReminderEngine`, wire scheduling/notification; `reminders` table
  read/write from Home.
- Caregiver pairing (`pair_configs`) + minimal `SyncEngine`.

**Milestone 4 — Caregiver app / sync + hardening**
- Full `SyncEngine` (suspended until network is opted in), conflict resolution,
  caregiver review flow (`caregiverStatus`), plus security hardening (backup
  rules, encryption-at-rest).

---

## Appendix: git history (evidence of progress)

```
7874c7b Documentation: Architecture and system design
35dbb21 Task 3.1: Gemma local LLM summarization (real, unconsumed)
965d4eb Task 2.5: Vosk speech recognition pipeline (real, unconsumed)
34a386e Task 2.4: FaceNet embedding pipeline (real, unconsumed)
4cc9179 Task 2.3: Real image capture + saving (Room write)
285a2b4 M2 Task 2.2: ML Kit face detection
d7c8d19 M2 Task 2.1: Face registration camera workflow
199d77d M2 Task 2.1: Camera foundation
0742eb0 M1 Task 1.3: Face registration wizard
4e4fdc2 M1 Task 1.2: People management module
9d0d7c8 M1 Task 1.1: Patient dashboard
4703701 M1: Foundation, persistence, AI contracts and design system
50e126b Initial Android project with stable dependencies
```

The progression is consistent: infrastructure (persistence, AI, design) was
completed before E2E features; the natural gap is wiring + recognition + memory.