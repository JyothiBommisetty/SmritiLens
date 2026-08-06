# RElens — Module Dependency Graph

> Package-level dependency graph for the RElens (SmritiLens) Android app.
>
> This app is a **single Gradle module** (`:app`). "Modules" below therefore
> refer to the **layers/packages** of the Clean Architecture (`core`, `data`,
> `domain`, `feature`, `navigation`, `di`) and their internal packages —
> not separate Gradle project modules.

## 1. Layer Dependency Rules

The architecture enforces a strict, unidirectional dependency direction.
Dependencies always point **downward** toward `core`; nothing in a lower layer
depends on a higher one.

```
feature ──► navigation ──► core/ui (+ core/common)
           feature ──► navigation        (feature owns UI; navigation wires it)

feature ──► domain/repository ──► core      (use repository interfaces)
data/repository ──► domain/repository ──► core
data/local  ──► core                    (entities use core/model enums)

di ──► feature + data + domain + core + navigation   (assembles everything)

core/ai ──► core/common (OperationResult) + core/model (enums)
core/ui  ──► core/common (if any)
MainActivity/MemoryAssistantApp ──► navigation + core/ui/theme
```

### Non-violations (what lower layers must NOT do)

- `core/ai` does **not** depend on `data`, `domain`, or any Android framework.
- `core/common` has **zero** dependencies.
- `core/model` is a leaf (pure shared enums: `CaptureAngle`, `CaregiverStatus`,
  `PatientResponse`, `ReminderStatus`, `RepeatRule`, `SourceType`).
- `data/local` is isolated to Room; ViewModels never touch DAOs directly — they
  go through `domain/repository` interfaces.
- CameraX is owned by `CameraControllerImpl`; ML Kit by
  `MLKitFaceDetectionEngine`; Vosk/Gemma/TFLite by `core/ai/impl`. No other
  layer imports those vendor APIs.

---

## 2. Dependency Graph

```
                         ┌────────────────────────────────┐
                         │  MainActivity / App            │
                         │  MemoryAssistantApplication    │
                         └──────────────┬─────────────────┘
                                        │ setContent
                                        ▼
                                ┌───────────────┐
                                │ MemoryAssistantApp (theme + NavHost) │
                                └───────┬───────┘
                                        │
                            ┌───────────▼───────────────┐
                            │     navigation/           │
                            │   AppNavHost · Routes     │
                            └───┬───────────────┬───────┘
                                │              │ registers destinations
                                │                │
        ┌───────────────────────┼────────────────┼───────────────────────┐
        ▼                       ▼                ▼                       ▼
 feature/*                 data/repository   domain/repository       core/
 (Screens + VMs)   ──►      (*Impl)      ──►  (interfaces)          │
│                    │                        │                      ├── core/ai (contracts → impl)
│  uses hiltViewModel                        ▼                      │   ├ contracts    ──► core/common
│  never Room/DAO                    data/local                      │   ├ models       ──► core/common
│                                    entities/DAOs                 │   ├ impl (TFLite/Vosk/Gemma)
│                                    converters / database       │   ├ exceptions
│                                        │                        │   └ placeholder
│                                        ▼                       │
│                                  core/model (enums)            ├── core/common (OperationResult)
│                                                                ├── core/model (enums)
│                                                                └── core/ui (components + theme)
│
        ┌───────────────────────────┐
        ▼                           ▼
     di/                           di/                    di/
 DatabaseModule               CameraModule              AiModule
 (provides Room+DAOs,         (binds                       (binds
  binds repositories)         controllers)                 engines)
```

### Feature package internals

Each `feature/*` module is self-contained and depends only on
`core/` (design system, common, model), `domain/repository`, `navigation`
(routes), and Hilt/Compose/Navigation — never on another feature.

```
feature/<name>/
  1. <Name>Navigation.kt   NavGraphBuilder.<name>Destination(...) — maps routes to screens
  2. <Name>Screen.kt       Composables collecting <Name>UiState
  3. <Name>ViewModel.kt    @HiltViewModel; injects repositories / engines / controllers
  4. <Name>UiState.kt      sealed UI state for the screen
```

---

## 3. Feature / Data / AI Consumers

### 3.1 Who consumes what (current wiring)

| Feature                                   | Depends on (injected)                                            | Consumes AI / data |
| ----------------------------------------- | ---------------------------------------------------------------- | ------------------ |
| `feature/home` (Dashboard)                | — (hard-coded `HomeViewModel`)                                   | none               |
| `feature/people` (list/detail/forms)     | — (sample `SAMPLE_PEOPLE`; `SavedStateHandle`)                | none               |
| `feature/faceRegistration` (wizard)      | `SavedStateHandle`                                             | none (UI state machine) |
| `feature/camera` (capture + detection)   | `CameraController`, `FaceDetectionEngine`, `FaceCaptureRepository`, `@ApplicationContext` | **ML Kit** (detect), **Room** (save capture) |
| `feature/conversation`                   | — (empty `@Inject constructor()`)                           | none               |
| `feature/memory`                         | —                                                              | none               |
| `feature/reminders`                      | —                                                              | none               |
| `feature/emergency`                      | —                                                              | none               |
| `feature/settings`                       | —                                                              | none               |
| `feature/splash`                         | `Constants` (delay)                                            | none               |
| `feature/onboarding`                     | —                                                              | none               |

### 3.2 AI engine wiring status

| Engine                                | Impl                    | Bound in `di/AiModule`? | Consumed by a feature? |
| ------------------------------------- | ----------------------- | ----------------------- | ---------------------- |
| `FaceEmbeddingEngine`                 | `TFLiteFaceEmbeddingEngine` | ✅                  | ❌ (not invoked yet)   |
| `SpeechRecognitionEngine`            | `VoskSpeechRecognitionEngine` | ✅                  | ❌                    |
| `SummarizationEngine`                | `GemmaSummarizationEngine` | ✅                  | ❌                    |
| `FaceRecognitionEngine`              | `PlaceholderFaceRecognitionEngine` (throws) | ❌ | ❌ |
| `KeywordExtractionEngine`            | —                       | ❌                       | ❌                    |
| `MemorySearchEngine`                 | —                       | ❌                       | ❌                    |
| `ReminderEngine`                     | —                       | ❌                       | ❌                    |
| `SyncEngine`                         | —                       | ❌                       | ❌                    |

### 3.3 Repositories bound in `di/DatabaseModule`

| Interface (domain)             | Impl (data)                 | Consumers                      |
| ------------------------------ | --------------------------- | ------------------------------ |
| `PersonRepository`             | `PersonRepositoryImpl`      | none yet                       |
| `FaceEmbeddingRepository` | `FaceEmbeddingRepositoryImpl` | none yet           |
| `FaceCaptureRepository`     | `FaceCaptureRepositoryImpl` | `CameraViewModel` (✅ write)   |
| `MemoryRepository`             | `MemoryRepositoryImpl`      | none yet                       |
| `ReminderRepository`           | `ReminderRepositoryImpl`    | none yet                       |
| `UnknownPersonRepository`      | `UnknownPersonRepositoryImpl` | none yet                     |
| `QuestionLogRepository`        | `QuestionLogRepositoryImpl` | none yet                       |
| `PairConfigRepository`         | `PairConfigRepositoryImpl`  | none yet                       |

---

## 4. External (third-party) dependencies per layer

Consolidated `app/build.gradle.kts` dependencies and where they are used
(layer, not just package):

| Dependency group                    | Used by layer                              | Purpose                          |
| ----------------------------------- | ------------------------------------------- | -------------------------------- |
| `androidx.compose.*` (BOM)          | `feature/*`, `core/ui`                      | UI                               |
| `androidx.navigation:navigation-compose` | `navigation/`, `feature/*`             | Type-safe nav                    |
| `androidx.hilt:hilt-navigation-compose` | `feature/*` (ViewModels)             | Hilt into Compose                |
| `com.google.dagger:hilt-android`  | `di/`, all `@Hilt`                 | DI                               |
| `androidx.room:room-*`             | `data/local`                               | Persistence                      |
| `androidx.camera:*`                | `feature/camera` (via `CameraControllerImpl`) | Camera preview + capture        |
| `com.google.mlkit:face-detection`   | `feature/camera` (via `MLKitFaceDetectionEngine`) | Real-time detection |
| `org.tensorflow:tensorflow-lite`    | `core/ai/impl` (FaceNet)                  | Embedding inference              |
| `com.alphacephei:vosk-android`       | `core/ai/impl` (STT)                       | Speech-to-text                   |
| `com.google.mediapipe:tasks-genai`   | `core/ai/impl` (Gemma)                | Local LLM                        |

Vendor APIs are confined to a single ownership class in each case, so swapping
an engine or backend does not ripple across layers:

- **CameraX** → `CameraControllerImpl`
- **ML Kit** → `MLKitFaceDetectionEngine`
- **TFLite** → `FaceModelLoader` / `TFLiteFaceEmbeddingEngine`
- **Vosk** → `SpeechModelLoader` / `VoskSpeechRecognitionEngine`
- **MediaPipe** → `GemmaModelLoader` / `GemmaSummarizationEngine`

---

## 4. How to read the graph for a new feature

To add a feature that, for example, creates a memory from a conversation:

1. **Feature layer** — `feature/<name>/<Name>ViewModel` injects the repository
   interface from `domain/repository` and the AI engine from
   `core/ai/contracts` (never the data impl directly).
2. **Domain layer** — if a new table is needed, add a `domain/repository`
   interface; it is implemented in `data/repository`.
3. **Data layer** — add/`data/local` entity + DAO + converters as needed; wire
   into `di/DatabaseModule`.
4. **DI** — bind the new engine implementation behind its contract in
   `di/AiModule` (or `di/CameraModule`).
5. **Navigation** — add a route in `navigation/NavRoutes.kt` and a
   `<feature>Destination` in the feature's `*Navigation.kt`; register it in
   `navigation/AppNavHost.kt`.

This keeps `core` clean (no vendor/Business dependencies), the feature layer
dependent only on contracts, and each third-party SDK isolated.

See `ARCHITECTURE.md` for the four flows and `SEQUENCE_DIAGRAMS.md` for
interaction diagrams.