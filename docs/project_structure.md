# RElens — Project Structure

> AI-Powered Wearable Memory Assistance System
> Milestone 0 — Tasks 0.1 (Foundation), 0.2 (Local Persistence) & 0.3 (AI Abstraction)
> Milestone 1 — Tasks 1.0 (Design System) & 1.1 (Patient Dashboard)

This document describes the Clean Architecture foundation established for the
RElens (SmritiLens) Android application.

## Tech Stack

| Concern              | Choice                                                       |
| -------------------- | ------------------------------------------------------------ |
| Language             | Kotlin 2.2.10                                                |
| Android Gradle Plugin| 9.2.1 (built-in Kotlin, new DSL)                             |
| UI                   | Jetpack Compose (Material 3, BOM 2026.02.01)                 |
| Navigation           | Navigation Compose 2.8.5 (type-safe `@Serializable` routes)  |
| DI                   | Hilt 2.59.2 + KSP 2.3.6                                      |
| Serialization        | kotlinx-serialization 1.9.0 (plugin 2.2.10) — approved add   |
| Persistence          | Room 2.8.4 (runtime, ktx, KSP compiler) — approved add       |
| On-device ML         | ML Kit face-detection 16.1.7 (Task 2.2) · TensorFlow Lite 2.16.1 (Task 2.4) · Vosk 0.3.75 (Task 2.5) · MediaPipe tasks-genai 0.10.27 (Task 3.1) — approved adds |
| minSdk / targetSdk   | 26 / 36                                                      |
| compileSdk           | 37                                                           |

> **Note:** `compileSdk` was raised from 36.1 to 37 (approved) because pinned
> dependencies (`core-ktx:1.19.0`, `lifecycle:2.11.0`) require it.
> `kotlinx-serialization` was added (approved) for the Navigation Compose
> type-safe route API and is reused by the Room `StringListConverter`.
> Room 2.8.4 was added (approved) for Milestone 0.2 — the version proven
> compatible with this project's KSP2 / AGP 9.2.1 toolchain.

## Layered Architecture

The codebase follows a unidirectional, clean architecture split into layers.
By Milestone 1 the persistence layer (Task 0.2), the AI abstraction layer
(Task 0.3), the reusable design system (Task 1.0), the patient dashboard
(Task 1.1), and the people management module (Task 1.2) are in place:
`data/local` (Room), `data/repository` (DAO-delegating implementations),
`domain/repository` (contracts), `di` (Hilt module), `core/model` (shared
enums), `core/ai` (contracts, models, exceptions, placeholders for every AI
capability), and `core/ui` (design tokens + component library). `domain/usecase`
and `core/util` remain empty reserved packages (kept via `.gitkeep`) for later
milestones.

```
com.smritilens.re_lens
├── core/                     # Cross-cutting concerns, no business logic
│   ├── ai/                   # AI abstraction layer (Task 0.3)
│   │   ├── contracts/        # Engine interfaces (face, speech, ...)
│   │   ├── models/           # Immutable AI I/O data classes
│   │   ├── exceptions/       # Sealed AIError hierarchy
│   │   ├── impl/             # Task 2.4/2.5/3.1: real engine pipelines
│   │   │                     #   2.4 FaceNet: FaceModelLoader, FacePreprocessor,
│   │   │                     #     FaceEmbeddingGenerator, TFLiteFaceEmbeddingEngine
│   │   │                     #   2.5 Vosk: SpeechModelLoader, VoskSpeechRecognitionEngine
│   │   │                     #   3.1 Gemma: GemmaModelLoader, GemmaSummarizationEngine
│   │   │                     #   shared: ModelLoadError
│   │   └── placeholder/      # Throwing placeholder engines (no impl)
│   ├── common/               # Constants, OperationResult<T>
│   ├── model/                # Shared enums (status, source, angles, ...)
│   ├── util/                 # RESERVED — extension helpers (M2+)
│   └── ui/
│       ├── components/       # Design system components (Task 1.0)
│       │                     #   AppTopBar, AppScaffold, PrimaryButton,
│       │                     #   SecondaryButton, DangerButton, QuickActionButton,
│       │                     #   InfoCard, ReminderCard, MemoryCard, OrientationCard,
│       │                     #   CaptureAngleCard, PositiveMemoryCard, EmergencyButton,
│       │                     #   SectionHeader, EmptyState, LoadingIndicator,
│       │                     #   LargeClock, ConfirmationDialog
│       └── theme/            # Color, Theme, Type + design tokens (Task 1.0)
│                             #   Spacing, Dimensions, Elevations, CornerRadius,
│                             #   AnimationDurations, Accessibility, TypographyExtensions
│
├── data/                     # Data layer
│   ├── local/                # Room: database, entities, DAOs, converters
│   ├── mapper/               # MemoryMapper: MemoryDraft ↔ MemoryEntity boundary (Task 4.4)
│   └── repository/           # Repository implementations (delegate to DAO)
│
├── domain/
│   ├── repository/           # Repository contracts (one per entity)
│   └── usecase/              # RESERVED — use cases (M2+)
│
├── feature/                  # One package per app feature
│   ├── splash/               # 2 s delay, then auto-navigates to Home
│   ├── onboarding/           # Placeholder screen
│   ├── home/                 # Patient dashboard (Task 1.1, sample data only)
│   ├── people/               # People management (Task 1.2, sample data only):
│   │                         #   list, detail, register, edit
│   ├── faceRegistration/     # Face registration wizard (Task 1.3, placeholder flow):
│   │                         #   capture steps + preview
│   ├── camera/               # Camera preview (Task 2.1A) + ML Kit face
│   │                         #   detection (Task 2.2) + real capture/save (Task 2.3);
│   │                         #   CameraController boundary
│   ├── conversation/         # Placeholder screen
│   ├── memory/               # Memory search (Task 5.2): text query →
│   │                         #   MemorySearchEngine → ranked MemoryCards
│   ├── reminders/            # Placeholder screen
│   ├── emergency/            # Placeholder screen
│   └── settings/             # Placeholder screen
│
├── navigation/               # App-level NavHost + @Serializable routes
├── di/                       # Hilt modules (DatabaseModule)
├── MainActivity.kt           # @AndroidEntryPoint; hosts MemoryAssistantApp()
├── MemoryAssistantApp.kt     # Root composable: theme + nav graph
└── MemoryAssistantApplication.kt  # @HiltAndroidApp entry point
```

See `docs/database.md` for the full persistence layer reference (schema,
entities, keys, relationships, converters, enums, DAOs).
See `docs/ai_architecture.md` for the full AI abstraction layer reference
(contracts, models, errors, placeholder engines, implementation plan).
See `docs/camera_architecture.md` for the camera foundation reference
(CameraX preview, permission flow, controller abstraction, ML Kit plans).
See `docs/face_detection.md` for the on-device face detection pipeline
(Camera → FrameAnalyzer → ML Kit → Overlay).

### AI Abstraction Layer (`core/ai`)

Interfaces define *what* the app needs from AI; real engine implementations
live in `core/ai/impl` (no FaceNet, Vosk, Gemma, ML Kit, CameraX, or Firebase
code outside of it — see `docs/ai_architecture.md`).

- `contracts/` — 7 engine interfaces: `FaceRecognitionEngine`,
  `SpeechRecognitionEngine`, `SummarizationEngine`, `KeywordExtractionEngine`,
  `MemorySearchEngine`, `ReminderEngine`, `SyncEngine`. All methods are
  `suspend` and return `OperationResult<T>`.
- `models/` — 10 immutable data classes used as engine I/O.
- `exceptions/` — sealed `AIError` base plus `RecognitionError`,
  `SpeechRecognitionError`, `SummarizationError`, `SearchError`, `SyncError`,
  and `ModelNotAvailableError`.
- `impl/` — real engines: Task 2.4 FaceNet embedding pipeline, Task 2.5 Vosk
  speech pipeline (see `ai_architecture.md`); `ModelLoadError` shared.
- `placeholder/` — engines that compile but always
  `throw UnsupportedOperationException("Not implemented yet.")`; they exist so
  features can wire the interfaces today and swap real engines later.
- `core/common/OperationResult` — project-wide sealed interface with `Success`,
  `Error`, `Loading`; the standard return type across the app.

### Dependency Rule

- `feature` → `navigation` → `core/ui` (+ `core/common`)
- `navigation` depends on `feature` modules to register destinations
- `data` depends on `core` and implements `domain/repository`
- `domain` depends on `core` (currently exposes `data/local` entity types so
  repository implementations can delegate directly to their DAOs)
- `core/ai` depends on `core/common` (`OperationResult`) and `core/model`
  (enums); it does **not** depend on `data`, `domain`, or any Android framework
- `core` has no dependencies on any other layer
- `domain/usecase` and `core/util` are reserved and currently empty

## Feature Module Shape

Every feature follows the same shape (multi-screen features add one
`<Name>Screen.kt` / `<Name>UiState.kt` / `<Name>ViewModel.kt` per screen):

```
feature/<name>/
├── <Name>Screen.kt       # @Composable screen ("<Name> Screen" for placeholders)
├── <Name>ViewModel.kt    # @HiltViewModel exposing StateFlow<UiState> only
├── <Name>UiState.kt      # UI state holder (sealed interface / data class)
└── <Name>Navigation.kt   # NavGraphBuilder extension registering the route(s)
```

| Feature      | Route           | Notes                                   |
| ------------ | --------------- | --------------------------------------- |
| splash       | `SplashRoute`   | 2 s delay → Home (ViewModel is wired)   |
| onboarding   | `OnboardingRoute`| Placeholder, back to Home              |
| home         | `HomeRoute`     | Patient dashboard: greeting, orientation, positive memory, next reminder, quick actions, today's memories, emergency (sample data) |
| people       | `PeopleRoute` / `PersonDetailRoute(personId)` / `RegisterPersonRoute` / `EditPersonRoute(personId)` | People management: list (cards, FAB), detail (edit/delete/capture faces), register + edit forms (validation, sample data) |
| faceRegistration | `FaceRegistrationWizardRoute(personId, personName)` | Face registration wizard (Task 1.3): 5 capture steps (Front/Left/Right/Up/Down) then preview; placeholder illustrations, returns to Person Detail |
| camera       | `CameraRoute(personId: String?, captureAngle: String?)` | Camera preview (Task 2.1A): runtime permission, lifecycle binding, `PreviewView`, permission/loading/unavailable states. Task 2.1B: launched from wizard with the capture angle; placeholder Capture returns to the wizard. Task 2.2: live ML Kit face detection with green bounding-box overlay + face status + head-pose debug. Task 2.3: real JPEG capture saved to `filesDir/face_captures/{personId}` + `FaceCaptureEntity` persisted via Room |
| unknownPeople | `UnknownPeopleReviewRoute` | Caregiver review of unknown people (Task 5.5): UNREVIEWED queue with Approve (optional label/relationship) / Reject. Task 5.6: APPROVED rows listed separately with "Save as Person", which promotes them into `people` + `face_embeddings` + `face_captures` and deletes the unknown row (case-insensitive duplicate guard) |
| conversation | `ConversationRoute`| Placeholder, back to Home             |
| memory       | `MemoryRoute`   | Memory search (Task 5.2): single-line text query → `MemorySearchEngine` (fixed `limit = 50`) → ranked `MemoryCard`s via `MemoryResultMapper`; Idle/Loading/Success/Empty/Error states |
| reminders    | `RemindersRoute`| Placeholder, back to Home               |
| emergency    | `EmergencyRoute`| Placeholder, back to Home               |
| settings     | `SettingsRoute` | Placeholder, back to Home               |

All routes are `@Serializable data objects` (or `data classes` carrying
arguments) in `navigation/NavRoutes.kt`, giving compile-time-safe navigation
via `composable<Route>` / `navigate(Route)` / `popUpTo<Route>`.

> Per Milestone 0 scope, placeholder screens render their name only with
> **no functionality** and no business logic. Only `SplashViewModel`
> drives navigation (auto-advance). `HomeViewModel` gained real dashboard
> state (clock loop + hardcoded samples) in Task 1.1, the people feature
> gained real screen/state/navigation scaffolding in Task 1.2, the face
> registration wizard (state machine + preview) landed in Task 1.3, and the
> camera feature gained a live CameraX preview (permission + lifecycle) in
> Task 2.1A and ML Kit face detection in Task 2.2 — none hold business logic.
> The remaining `@HiltViewModel`s are
> present as the required per-feature skeleton and will be wired to their
> screens as each feature gains real state in later milestones.

## Navigation

- `navigation/NavRoutes.kt` — the fourteen `@Serializable` route objects:
  ten top-level `data object`s plus `PersonDetailRoute(personId)`,
  `RegisterPersonRoute`, `EditPersonRoute(personId)`,
  `FaceRegistrationWizardRoute(personId, personName)`, and
  `CameraRoute(personId: String?, captureAngle: String?)`.
- `navigation/AppNavHost.kt` — root `NavHost`; start destination is `SplashRoute`.
  Each feature registers its destination(s) via a `NavGraphBuilder` extension;
  the people extension registers four routes (list, detail, register, edit),
  the face registration extension registers the wizard route, the camera
  extension registers the camera preview, and the unknownPeople extension
  registers the caregiver review screen (`UnknownPeopleReviewRoute`).

### Launch flow

```
splash ──(2s)──► home ──► onboarding / people / camera / conversation /
                          memory / reminders / emergency / settings
```

Home is the navigation hub, so every placeholder screen is reachable in one
tap, satisfying the "all placeholders reachable" verification criterion. Each
feature screen provides a "Back" affordance (via `AppTopBar`) that pops the
back stack.

### People flow

```
People ──► PersonDetail(personId) ──► EditPerson(personId)
   │              │
   └──► RegisterPerson
```

- List → Detail carries `personId`; Detail → Edit carries `personId`. The
  detail/edit ViewModels read the argument from their `SavedStateHandle`
  (`personId`), falling back to the first sample person.
- List FAB "Add Person" → `RegisterPerson`; Save on Register/Edit pops back;
  Delete on Detail pops back after confirmation.

### Face registration flow

```
PersonDetail ──Capture Faces──► FaceRegistrationWizard(personId, personName)
   ▲                                      │
   └──────────Finish / Cancel / Back──────┘
```

- Wizard order: Front → Left → Right → Up → Down → Preview → Finish.
  `FaceRegistrationViewModel` owns the step state machine
  (`FaceRegistrationUiState.Capture` / `.Preview`, `FaceCaptureStep`,
  `CaptureProgress`); Next advances, Back reverts (at step 1 it exits), Skip
  is disabled, Retake restarts at Front.
- Finish, Cancel, and top-bar Back all pop back to Person Detail. Illustrations
  are placeholders — no CameraX / ML Kit / AI is involved.

### Face registration → camera flow (Task 2.1B / 2.3)

```
CaptureStep (Front / Left / Right / Up / Down)
   │  "Capture {angle}" → navigate(CameraRoute(personId, captureAngle))
   ▼
CameraPreviewScreen ──preview──► "Capture {angle}" ──capture + save──► popBackStack
```

- Each wizard step now offers a `PrimaryButton` that launches
  `CameraPreviewScreen` with the person's id and the step's angle.
- The camera screen shows a "Required angle" banner. Since Task 2.3 the
  "Capture {angle}" button takes a real photo, saves it to
  `filesDir/face_captures/{personId}/{ANGLE}_{ts}.jpg`, and persists a
  `FaceCaptureEntity` (Room) before returning to the wizard via `onCaptured`.
- Back from the camera screen (top bar) also returns to the wizard.

## Shared UI (`core/ui`)

Design system (Task 1.0) — see `docs/design_system.md` for the full reference
(component library, spacing, type scale, color usage, accessibility rules).

- `components/AppTopBar` — Material 3 centered top app bar with an optional
  back action.
- `components/AppScaffold` — standard scaffold (top bar + content box) used by
  every screen so all screens share identical chrome and insets handling.
  Optional `floatingActionButton` slot (Task 1.2) hosts the People list's
  "Add Person" `ExtendedFloatingActionButton`.
- `components/` (Task 1.0) — 15 stateless components: `PrimaryButton`,
  `SecondaryButton`, `DangerButton`, `QuickActionButton`, `EmergencyButton`,
  `InfoCard`, `ReminderCard`, `MemoryCard`, `OrientationCard`,
  `CaptureAngleCard`, `PositiveMemoryCard`, `SectionHeader`, `EmptyState`,
  `LoadingIndicator`, `LargeClock`, `ConfirmationDialog`.
  All are Material 3 based, theme/dynamic-color aware, and enforce a ≥ 48dp
  touch target.
- `theme/` — `RElensTheme` (dynamic color on Android 12+, light/dark schemes),
  `Color`, `Typography`, plus design tokens: `Spacing`, `Dimensions`,
  `Elevations`, `CornerRadius`, `AnimationDurations`, `Accessibility`, and
  `TypographyExtensions`.
- `feature/home` (Task 1.1) — the Home screen is the patient dashboard
  (time-based greeting, temporal orientation, positive memory, next reminder,
  quick actions, today's memories, emergency). Since Task 5.1 the memory
  sections are driven by real Room data: `HomeViewModel` observes
  `MemoryRepository.observeAll()` combined with the per-minute clock, and
  `HomeMemoryMapper` maps `MemoryEntity`s to dashboard items (title derived
  from summary; `Today`/`Yesterday`/`MMMM d` dates; newest-first today's
  memories; newest positive-memory selection with a neutral fallback). The
  next-reminder card keeps its `SAMPLE_NEXT_REMINDER` placeholder.
- `feature/people` (Task 1.2) — the People Management module. Feature-scoped
  composables (`PersonCard`, `CaregiverStatusBadge`, `PersonForm`,
  `CaptureFacesSection`, profile placeholder, detail rows) compose the design
  system; `Person` + `SAMPLE_PEOPLE` (hardcoded) back all four screens. No
  repository, Room, AI, or camera code.
- `feature/faceRegistration` (Task 1.3) — the Face Registration wizard.
  `FaceRegistrationWizardScreen` switches between `CaptureStep` (per-angle
  UI: required angle, illustration placeholder, instruction, segmented
  `CaptureProgressIndicator`, Next/Back, disabled Skip) and
  `FaceRegistrationPreview` (five placeholder thumbnails with "Captured"
  status, Retake/Finish/Cancel). Driven by `FaceRegistrationViewModel`
  (hardcoded step state machine) — no CameraX, ML Kit, AI, Room, or
  repositories.
- `feature/camera` (Task 2.1A + 2.2 + 2.3) — live CameraX preview with
  on-device face detection and real capture/saving. `CameraPreviewScreen`
  renders `PreviewView` across four `cameraStatus` values (`PERMISSION_REQUIRED`,
  `LOADING`, `PREVIEW`, `UNAVAILABLE`); a runtime permission launcher drives
  the grant flow. An `ImageAnalysis` use case feeds `FrameAnalyzer`
  (`feature/camera/analyzer`), which forwards each frame to a
  `FaceDetectionEngine` (`MLKitFaceDetectionEngine`, both in `core/vision`) on
  a background scope; results fold into `CameraUiState` (`detectedFaces`,
  `isFaceDetected`, `faceCount`) and are drawn as green rectangles plus a
  face-status panel and a removable debug panel (yaw/pitch/roll/tracking ID).
  An `ImageCapture` use case powers `CameraViewModel.capturePhoto`, which
  writes a JPEG to `filesDir/face_captures/{personId}` and persists it as a
  `FaceCaptureEntity` through `FaceCaptureRepository`. `CameraViewModel`
  exposes the states and relays bind/capture outcomes through the
  `CameraController` interface — all CameraX lives behind
  `CameraControllerImpl` and all ML Kit behind the detection engine (see
  `docs/camera_architecture.md`, `docs/face_detection.md`).
- `feature/unknownPeople` (Tasks 5.4–5.6) — the caregiver review queue for
  unrecognized faces, read from the `unknown_people` table via
  `UnknownPersonRepository`. Task 5.5 surfaces only UNREVIEWED rows
  (`UnknownPeopleReviewViewModel` → `UnknownPeopleReviewMapper.unreviewedQueue`)
  with Approve (optional label/relationship) / Reject, each persisting the new
  `CaregiverStatus` through `update()`. Task 5.6 adds an Approved section and a
  "Save as Person" action: `UnknownPeoplePromotionViewModel` delegates to the
  JVM-testable `UnknownPersonPromoter`, which checks a case-insensitive
  duplicate name via `PersonRepository.getPersonByName` (new `COLLATE NOCASE`
  DAO query), then maps the approved row through `UnknownPersonPromotionMapper`
  into a `PersonEntity` + `FaceEmbeddingEntity` (embedding reused verbatim,
  synthesized FRONT angle) + `FaceCaptureEntity`, and only then deletes the
  unknown row (see `docs/unknown_person_promotion.md`). No schema, migration or
  navigation change; raw exceptions and embeddings never reach the UI.

## Dependency Injection

- `MemoryAssistantApplication` — `@HiltAndroidApp`
- `MainActivity` — `@AndroidEntryPoint`
- Manifest: `<application android:name=".MemoryAssistantApplication" .../>`
- Every feature ships a `@HiltViewModel` (`hiltViewModel()` ready). Wired
  today: `SplashViewModel` (auto-advance), `HomeViewModel` (dashboard clock +
  Room memories via `MemoryRepository`), the four people ViewModels (list,
  detail, register, edit), `FaceRegistrationViewModel` (wizard step machine),
  `CameraViewModel` (permission + preview states),
  `ConversationCaptureViewModel` (session + artifact → durable submission via
  the app-lived `ConversationArtifactDurabilityCoordinator`, observing its
  `status` side channel for the existing snackbar), and `MemoryViewModel`
  (text search over the `MemorySearchEngine`).
- `di/DatabaseModule` — Hilt `SingletonComponent` module providing the singleton
  `MemoryAssistantDatabase`, all eight DAOs, the `MIGRATION_1_2` schema
  migration, and `@Binds` bindings from each `data/repository/*Impl` to its
  `domain/repository` interface.
- `di/CameraModule` — `@Binds` `CameraController` to `CameraControllerImpl`
  (`@Singleton`, `@ApplicationContext` injected) and `FaceDetectionEngine` to
  `MLKitFaceDetectionEngine` (unscoped, one per `CameraViewModel`).
- `di/ConversationDurabilityModule` — Hilt `object` module (Task 5.8) binding
  `ConversationArtifactDurabilityStore` to the JSON-file-backed
  `FileConversationArtifactDurabilityStore`
  (`filesDir/conversation_artifact_staging`) and
  `ConversationArtifactDurabilityCoordinator` to the app-lived
  `ConversationArtifactProcessor` (wrapping the existing
  `ConversationMemoryProcessor`).

## Build Verification

| Command                                        | Result |
| ---------------------------------------------- | ------ |
| `./gradlew :app:assembleDebug`                 | PASS   |
| `./gradlew :app:testDebugUnitTest`             | PASS   |
| `./gradlew :app:compileDebugAndroidTestKotlin` | PASS   |
| `./gradlew :app:lintDebug`                     | PASS   |

Hilt's compile-time tasks (`hiltSyncDebug`, `hiltAggregateDepsDebug`,
`hiltJavaCompileDebug`) validate the DI graph on every build.

Lint reports no actionable warnings: the remaining findings are informational
only (`NewerVersionAvailable`, `GradleDependency`, `AndroidGradlePluginVersion`,
`OldTargetApi`, `UseTomlInstead`) — versions are pinned per task rules.

> Runtime smoke test (app launches, splash advances to Home, all screens
> reachable) requires a connected device or emulator — none was available in
> this environment.

## Rules Observed

- Only `app/build.gradle.kts`, `gradle/libs.versions.toml`, Kotlin sources,
  `AndroidManifest.xml`, XML resources, and `docs/` were changed.
- `gradle-wrapper.properties`, `settings.gradle.kts`, root `build.gradle.kts`,
  `gradle.properties`, and Kotlin/AGP/Compose/SDK versions were left untouched.
- New dependency additions: kotlinx-serialization (plugin + runtime, Task 0.1),
  Room 2.8.4 (runtime, ktx, KSP compiler, Task 0.2), CameraX 1.6.1
  (core, camera2, lifecycle, view — Task 2.1A), and ML Kit face-detection
  16.1.7 (Task 2.2) — all approved. Existing versions were never bumped.
- Task 0.3 added **no** dependencies: `core/ai` uses only the Kotlin standard
  library plus existing `core/common` / `core/model` types.
- Task 1.0 added **no** dependencies and no icons: the design system is built
  entirely on the existing Material 3 primitives and typography.
- Task 1.1 added **no** dependencies and made no repository/Room/AI/navigation
  changes: the dashboard composes existing components with hardcoded sample
  state from `HomeViewModel`.
- Task 1.2 added **no** dependencies and no repository/Room/AI/camera code:
  the people module is UI + state + navigation only, backed by hardcoded
  `SAMPLE_PEOPLE`. Only `AppScaffold` gained an optional `floatingActionButton`
  slot; `NavRoutes.kt` / `AppNavHost.kt` were extended for the three new
  people routes.
- Task 1.3 added **no** dependencies and no CameraX / ML Kit / FaceNet / AI /
  Room / repository code: the face registration wizard is a placeholder user
  flow (illustration placeholders, hardcoded step state machine). New
  `feature/faceRegistration` package; Person Detail's "Capture Faces" button
  now launches the wizard via `FaceRegistrationWizardRoute`.
- Task 2.1A added **only** the four CameraX artifacts (no ML Kit, no image
  analysis, no video, no extensions): camera preview + permission + lifecycle.
  `CameraControllerImpl` is the sole owner of CameraX classes; the ViewModel
  and screen never import `ProcessCameraProvider`/`Preview`/`CameraSelector`.
- Task 2.1B added **no** dependencies: the wizard's capture steps now navigate
  to the existing camera screen via `CameraRoute(angle)`. Capture remains a
  placeholder (no image saved) — the camera screen pops back to the wizard on
  `onCaptured`.
- Task 2.2 added **only** ML Kit face-detection 16.1.7 (plus declaring the
  already-transitive `androidx.camera:camera-core` explicitly for
  `ImageAnalysis`): on-device detection only. No FaceNet, no recognition, no
  Room/repositories, no Firebase, no capture/image saving, no business logic.
  `MLKitFaceDetectionEngine` is the only class importing `com.google.mlkit.*`;
  `FrameAnalyzer` closes every `ImageProxy` and runs detection on a background
  scope.
- Task 2.3 added **no** dependencies: real capture + image saving. An
  `ImageCapture` use case is bound alongside `Preview`/`ImageAnalysis`;
  `CameraController.captureImage` writes JPEGs; `CameraViewModel.capturePhoto`
  saves to `filesDir/face_captures/{personId}` and persists a new
  `FaceCaptureEntity` (Room v2, `MIGRATION_1_2`, `FaceCaptureDao` +
  `FaceCaptureRepositoryImpl`) — Room stays behind the repository. No FaceNet,
  recognition, Firebase, video, or business logic. No existing versions changed.
- Task 2.4 added **only** `org.tensorflow:tensorflow-lite:2.16.1` (approved):
  the FaceNet embedding pipeline. `FaceEmbeddingEngine` +
  `TFLiteFaceEmbeddingEngine` (interface + impl), `FaceModelLoader`
  (loads `face_embedding.tflite` from assets, returns `null`/typed
  `ModelNotAvailableError` when absent), `FacePreprocessor` (`[1,160,160,3]`
  tensor, `[-1,1]`), `FaceEmbeddingGenerator` (real inference only — never
  fabricates), `FaceEmbeddingResult` model. Bound via `di/AiModule`. No
  recognition, cosine similarity, Room/repository access, or fake embeddings.
- Task 2.5 added `com.alphacephei:vosk-android:0.3.75` (approved): the Vosk
  speech-to-text pipeline. `SpeechRecognitionEngine` +
  `VoskSpeechRecognitionEngine` (interface + impl), `SpeechModelLoader`
  (resolves a model from `filesDir/vosk-model` or `assets/vosk-model-en-us`,
  returns `null`/typed `ModelNotAvailableError` when absent), real
  `org.vosk.Recognizer` transcription on `Dispatchers.Default` (never
  fabricates), `SpeechTranscript` result. Bound via `di/AiModule`. No audio
  capture, UI, repository access, or fake transcripts.
- Task 3.1 added `com.google.mediapipe:tasks-genai:0.10.27` (approved): the
  Gemma local-LLM pipeline. `SummarizationEngine` + `GemmaSummarizationEngine`
  (interface + impl), `GemmaModelLoader` (resolves a `.gguf` model from
  `filesDir/gemma_model.gguf` or `assets/gemma_model.gguf`, returns
  `null`/typed `ModelNotAvailableError` when absent), real
  `LlmInference.generateResponse` inference on `Dispatchers.Default` (never
  fabricates), parsed `ConversationSummary` result. Bound via `di/AiModule`.
  No UI, repository access, keyword/reminder extraction, or fake summaries.
- Task 4.4 added **no** dependencies and **no schema change**: the persistence
  boundary for memories. `data/mapper/MemoryMapper` maps the Task 4.3
  `MemoryDraft` ↔ `MemoryEntity` field-for-field (title has no Room column —
  documented, not silently dropped); the existing authoritative
  `MemoryRepository` / `MemoryRepositoryImpl` / `MemoryDao` are reused verbatim
  (suspend/Flow, DAO-delegating). Repository failures propagate unchanged per
  the codebase convention (no new result/error architecture); keywords keep the
  existing `StringListConverter`. First Room instrumentation test
  (`MemoryRepositoryInstrumentedTest`, in-memory database, 14 scenarios).
- Task 4.5 added **no** dependencies and **no schema change**: the memory search
  engine. `core/memory/search/` `MemorySearchEngine`/`MemorySearchEngineImpl` —
  a deterministic, read-only search over the existing `MemoryRepository`
  (`MemorySearchQuery`: text/person/date/keywords/limit, all optional,
  AND-combined; `personId` filters via `observeByPersonId`, the rest in memory —
  documented limitation, no DAO access). Case-insensitive, whitespace-normalized
  matching with a documented weighted ranking (`score desc → dateTime desc →
  memoryId asc`); typed `MemorySearchException`. Bound in `di/MemoryModule`; 19
  pure-JVM tests against a fake repository.
- Task 4.6 added **no** dependencies and **no schema change**: the repeated
  question detection engine. `core/memory/question/`
  `RepeatedQuestionDetector`/`RepeatedQuestionDetectorImpl` — a read-only,
  deterministic engine that detects whether a new question repeats a recent
  question within a configurable window (default 10 min) at a configurable
  Jaccard threshold (default 0.5). `QuestionNormalization` (lowercase
  Locale.ROOT, contraction expansion, punctuation/whitespace cleanup, stop-word
  removal, no LLM),
  `RepeatedQuestionResult`, typed `RepeatedQuestionException`
  (`EmptyQuery`/`InvalidWindow`/`InvalidThreshold`). Queries the existing
  `QuestionLogRepository` only (times filtered in memory; no DAO bypass);
  tie-break score → newest timestamp → ascending `questionId`; `repeatCount`
  read from the matched `QuestionLogEntity.repeatCount`. Bound in
  `di/MemoryModule`; 24 pure-JVM tests against a fake repository. See
  `docs/repeated_question_detection.md`.
- Task 4.7 added **no** dependencies and **no schema change**: the conversation
  → memory orchestration. `core/memory/pipeline/`
  `ConversationMemoryPipeline`/`ConversationMemoryPipelineImpl` — a suspend
  orchestrator that turns a completed `core/conversation.ConversationArtifact`
  into a persisted memory in a fixed order: `core.memory.SummarizationEngine`
  (`ConversationSummary`) → `KeywordExtractionEngine` (`KeywordExtractionResult`)
  → `MemoryBuilder` (`MemoryDraft`) → the existing `MemoryMapper.toEntity()`
  (`MemoryEntity`) → `MemoryRepository.insert()`. Failure in any stage throws a
  typed `ConversationMemoryPipelineException` identifying the stage
  (`SUMMARIZATION`/`KEYWORD_EXTRACTION`/`MEMORY_BUILD`/`PERSISTENCE`) and
  preserving the original `cause`; cancellation propagates unchanged. The
  caller-provided `MemoryBuildMetadata` (person/location/importance/source/
  positive flag) is passed to the builder unchanged; the result carries the
  persisted `MemoryEntity` (identity = `memoryId`, not the repository rowid)
  plus non-persisted provenance (`conversationId`, `startTime`, `endTime`,
  `durationMillis`, `language`). No deduplication: re-processing the same
  artifact creates two memories (documented future hardening). Bound in
  `di/MemoryModule`; 22 pure-JVM tests against recording fakes. See
  `docs/conversation_memory_pipeline.md`.
- Task 5.1 added **no** dependencies and **no schema change**: the patient
  conversation → memory **end-to-end integration**. `feature/conversation/session`
  gained `ConversationMemoryProcessor` — a thin, patient-safe `suspend` adapter
  that forwards a `ConversationArtifact` (with the default `MemoryBuildMetadata`)
  to the Task 4.7 pipeline and folds the outcome into a fixed message
  (`"Memory saved"` or a per-stage safe string; `CancellationException`
  rethrown). `ConversationCaptureViewModel` now injects the pipeline, collects
  `ConversationController.artifacts`, and emits snackbar-only
  `"Saving memory..."` / result messages on a separate one-shot
  `memoryMessage` state (the existing `errorMessage` mechanism is untouched);
  `ConversationCaptureScreen` shows it through the existing `SnackbarHost`
  (Task 5.8 moved this artifact hand-off into the app-lived durability
  coordinator — see below).
  On Home, `HomeViewModel` injects `MemoryRepository` and rebuilds the dashboard
  from `observeAll()` combined with the 60 s clock; `feature/home`
  `HomeMemoryMapper` (pure) maps `MemoryEntity` → `HomeUiState.MemoryItem`
  (title derived from summary per `MemoryMapper.toDraft`; `Today`/`Yesterday`/
  `MMMM d` dates; today-filtered, newest-first), and selects the newest positive
  memory with a neutral fallback. `HomeScreen`/`HomeUiState` unchanged;
  `SAMPLE_TODAYS_MEMORIES`/`SAMPLE_POSITIVE_MEMORY` removed; `SAMPLE_NEXT_REMINDER`
  kept. 10 + 10 pure-JVM tests (processor + mapper). See
  `docs/conversation_memory_pipeline.md`.
- Task 5.2 added **no** dependencies and **no schema change**: the patient
  **memory search UI**. `feature/memory` gained `MemoryUiState`
  (Idle/Loading/Success/Empty/Error), `MemoryViewModel` (injects the
  `MemorySearchEngine` interface only — never the repository/DAO/database —
  and runs a search with a fixed `limit = 50` from an explicit user action;
  blank queries stay Idle, `CancellationException` rethrown, all other
  failures folded into safe user-facing messages), `MemoryScreen` (single-line
  `OutlinedTextField` + `PrimaryButton`/IME-search action, `LoadingIndicator`,
  `LazyColumn` of `MemoryCard`s preserving engine order, `EmptyState` for
  Idle/Empty/Error), and the pure `MemoryResultMapper` (`MemorySearchResult`
  → `MemoryItem` → `MemoryCard`; title derived from summary, `Today`/
  `Yesterday`/`MMMM d` dates via the same convention as `HomeMemoryMapper`,
  current date taken as an explicit input for determinism).   8 pure-JVM mapper
  tests. The Task 4.5 engine is now consumed by a feature. See
  `docs/memory_search_ui.md`.
- Task 5.8 added **no** dependencies and **no schema change** (feature commit
  `XXXXXXXX`, pending): durable conversation-artifact processing. New
  `feature/conversation/durability/` — `ConversationArtifactDurabilityStore`
  (stage / pending / complete) with the JSON-file-backed
  `FileConversationArtifactDurabilityStore`
  (`filesDir/conversation_artifact_staging`, temp-file + rename writes so
  readers only see complete files, malformed files skipped, unsafe ids
  rejected), and `ConversationArtifactDurabilityCoordinator` +
  `ConversationArtifactProcessor` — an app-lived worker (own `CoroutineScope`,
  idempotent `start()` called from `MemoryAssistantApplication.onCreate`) that
  replays anything still staged on startup, dedups by `conversationId`
  in-process, retries up to 3 times with backoff, deletes the staged copy only
  after the pipeline reports the pinned `"Memory saved"` success string
  (keeping it otherwise for the next restart), and never swallows
  `CancellationException`. `ConversationController` now submits every finalized
  artifact to the coordinator — its `artifacts` flow is removed — and
  `ConversationCaptureViewModel` observes the coordinator's broadcast `status`
  side channel (`"Saving memory..."` / `"Memory saved"` / stage-safe failure)
  instead of running the pipeline itself. Wired via `di/ConversationDurabilityModule`
  (Hilt `object`). 20 new pure-JVM tests (9 store + 11 processor), plus
  `ConversationControllerTest` extended to 10 (recording fake coordinator). See
  `docs/conversation_artifact_durability.md`.
- No TODOs, no fake implementations, no commented-out code. Placeholder AI
  engines throw `UnsupportedOperationException("Not implemented yet.")`.
- `domain/usecase` and `core/util` remain reserved empty packages via
  `.gitkeep` for upcoming milestones.

## Milestone Status

- **Milestone 0 — Task 0.1 (done):** Foundation. Clean Architecture skeleton,
  Hilt DI, type-safe navigation, Material 3 theme, 10 placeholder feature
  modules. All screens display their name only.
- **Milestone 0 — Task 0.2 (done):** Local persistence layer. Room database
  `MemoryAssistantDatabase` (v1, schema export), 7 entities (including the
  normalized `FaceEmbeddingEntity` table), converters, enums, 7 DAOs, repository
  interfaces + implementations, Hilt `DatabaseModule`. See `docs/database.md`.
- **Milestone 0 — Task 0.3 (done):** AI abstraction layer. 7 engine contracts,
  10 AI models, sealed `AIError` hierarchy, `OperationResult<T>`, and 5
  throwing placeholder engines in `core/ai`. No AI implementations, no new
  dependencies. See `docs/ai_architecture.md`.
- **Milestone 1 — Task 1.0 (done):** Design system. Design tokens in
  `core/ui/theme` (spacing, dimensions, elevations, corner radius, animation,
  accessibility, typography extensions), a full accessible Material 3 type
  scale, and 15 reusable stateless components in `core/ui/components`.
  See `docs/design_system.md`.
- **Milestone 1 — Task 1.1 (done):** Patient dashboard. `HomeScreen` was
  converted from the component showcase into a production-ready dashboard
  (time-based greeting, temporal `OrientationCard`, `PositiveMemoryCard`,
  next-reminder `ReminderCard`, four `QuickActionButton`s, Today's Memories
  with `EmptyState` fallback, bottom `EmergencyButton`). `HomeUiState` was
  expanded (`Loading` + `Dashboard`) and `HomeViewModel` feeds it with a
  per-minute clock loop and hardcoded sample data — no repositories, Room,
  AI, business logic, or navigation changes.
- **Milestone 1 — Task 1.2 (done):** People Management module. Four screens
  (People List with `PersonCard`s + "Add Person" FAB, Person Detail with
  profile placeholder / details / Edit / Delete / Capture Faces, Register +
  Edit person forms with validation and prefilled sample data) and four
  `@HiltViewModel`s exposing `PeopleUiState`, `PersonDetailUiState`,
  `RegisterPersonUiState`, `EditPersonUiState`. Navigation added for
  `PersonDetailRoute(personId)`, `RegisterPersonRoute`, `EditPersonRoute`
  (detail/edit read `personId` from `SavedStateHandle`). `AppScaffold`
  gained an optional `floatingActionButton` slot. No repositories, Room, AI,
  camera, or business logic — hardcoded `SAMPLE_PEOPLE` only.
- **Milestone 1 — Task 1.3 (done):** Face Registration wizard. New
  `feature/faceRegistration` module with `FaceRegistrationWizardScreen`
  hosting `CaptureStep` (Front → Left → Right → Up → Down; required angle,
  illustration placeholder, instructions, segmented `CaptureProgressIndicator`,
  Next/Back, disabled Skip) and `FaceRegistrationPreview` (five placeholder
  thumbnails with "Captured" badges, Retake/Finish/Cancel). `FaceRegistrationUiState`
  (`Capture` / `Preview`), `FaceCaptureStep`, and `CaptureProgress` back a
  hardcoded `FaceRegistrationViewModel` state machine; Finish/Cancel/Back pop
  back to Person Detail. No CameraX, ML Kit, FaceNet, AI, Room, repositories,
  or dependency changes — placeholder flow only.
- **Milestone 2 — Task 2.1A (done):** Camera Infrastructure. CameraX 1.6.1
  (core, camera2, lifecycle, view) added to the version catalog; manifest
  declares `CAMERA` permission + `android.hardware.camera.any`. New
  `CameraController` interface (permission, availability, `bindPreview`,
  `unbind`) with `CameraControllerImpl` (`@Singleton`, the only class touching
  CameraX) bound via `di/CameraModule`. `CameraPreviewScreen` renders
  `PreviewView` across `PERMISSION_REQUIRED` / `LOADING` / `PREVIEW` /
  `UNAVAILABLE` (a `cameraStatus` enum on `CameraUiState`), with a runtime
  permission launcher and lifecycle-aware binding. No ML Kit, image analysis,
  capture, or wizard navigation. See `docs/camera_architecture.md`.
- **Milestone 2 — Task 2.1B (done):** Wizard integration. Each
  `CaptureStep` gains a "Capture {angle}" `PrimaryButton` that navigates to
  `CameraPreviewScreen` via `CameraRoute(angle: String?)` carrying the step's
  `displayName`. The camera screen shows a "Required angle" banner and a
  placeholder "Capture {angle}" button; tapping it (or Back) pops back to the
  same wizard step — no image is captured or saved yet.
- **Milestone 2 — Task 2.2 (done):** On-device face detection. ML Kit
  face-detection 16.1.7 added; `ImageAnalysis` bound alongside the preview.
  `FrameAnalyzer` → `FaceDetectionEngine` → `MLKitFaceDetectionEngine` return
  immutable `DetectedFace` / `BoundingBox` / `FaceLandmarks` / `HeadPose`
  models; `CameraPreviewScreen` draws green rectangles and shows
  `Face Detected` / `No Face Detected` plus Head Yaw / Pitch / Roll. Frames
  are processed on a background scope, only the latest frame is handled, and
  every `ImageProxy` is closed. No FaceNet, recognition, Room, Firebase, or
  image capture. See `docs/face_detection.md`.
- **Milestone 2 — Task 2.3 (done):** Real capture + image saving. `ImageCapture`
  bound alongside `Preview`/`ImageAnalysis`; `CameraController.captureImage`
  writes a JPEG to `filesDir/face_captures/{personId}/{ANGLE}_{ts}.jpg`.
  `CameraViewModel.capturePhoto` persists a `FaceCaptureEntity` (new `face_captures`
  Room table, schema v1 → v2 via `MIGRATION_1_2`, `FaceCaptureDao`,
  `FaceCaptureRepository`/`FaceCaptureRepositoryImpl`) and then returns to the
  wizard. `CameraRoute` now carries `personId` + `captureAngle`. No FaceNet,
  recognition, Firebase, or business logic. See `docs/camera_architecture.md`.
- **Milestone 2 — Task 2.4 (done):** FaceNet embedding pipeline. Added
  `org.tensorflow:tensorflow-lite:2.16.1`. New `core/ai/impl` package:
  `FaceModelLoader` (loads `face_embedding.tflite` from assets), `FacePreprocessor`
  (`[1,160,160,3]` tensor, `[-1,1]`), `FaceEmbeddingGenerator` (real inference),
  `TFLiteFaceEmbeddingEngine` (implements new `FaceEmbeddingEngine` contract),
  `FaceEmbeddingResult` model; `ModelNotAvailableError` subtype; `di/AiModule`
  binding. Missing model → typed `OperationResult.Error`, never a crash or fake
  embedding. No recognition, matching, cosine similarity, Room, or repositories.
  See `docs/ai_architecture.md`.
- **Milestone 2 — Task 2.5 (done):** Vosk speech-to-text pipeline. Added
  `com.alphacephei:vosk-android:0.3.75`. `SpeechRecognitionEngine` contract +
  `VoskSpeechRecognitionEngine` impl, `SpeechModelLoader` (resolves a model from
  `filesDir/vosk-model` or `assets/vosk-model-en-us`, `null` when absent),
  `ModelNotAvailableError` for a missing model, `SpeechTranscript` result.
  `di/AiModule` binding. Real `org.vosk.Recognizer` transcription only — never
  fabricated. No audio capture, UI, repositories, or Room.
  See `docs/ai_architecture.md`.
- **Milestone 2 — Task 3.1 (done):** Gemma local-LLM summarization pipeline.
  Added `com.google.mediapipe:tasks-genai:0.10.27`. `SummarizationEngine`
  contract + `GemmaSummarizationEngine` impl, `GemmaModelLoader` (resolves a
  `.gguf` model from `filesDir/gemma_model.gguf` or `assets/gemma_model.gguf`,
  `null` when absent), `ModelNotAvailableError` for a missing model, parsed
  `ConversationSummary` result. `di/AiModule` binding. Real
  `LlmInference.generateResponse` inference only — never fabricated. No UI,
  repositories, Room, keyword/reminder extraction.
  See `docs/ai_architecture.md`.
- **Milestone 1 (future):** `core/util` fill-in; onboarding flow; Settings
  persistence (DataStore); wire repositories into feature ViewModels/use cases.
- **Milestone 2 (future):** `domain/usecase` fill-in; embedding-matching /
  recognition on top of the Task 2.4 pipeline; keyword/reminder extraction on
  top of the Task 3.1 LLM; recognition workflows.
- **Milestone 3+ (future):** FaceNet recognition completion, Vosk
  conversation, Gemma local AI, Reminders via WorkManager/AlarmManager,
  emergency features, wearable pairing.
