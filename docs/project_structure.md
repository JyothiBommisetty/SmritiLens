# RElens — Project Structure

> AI-Powered Wearable Memory Assistance System
> Milestone 0 — Task 0.1: Project Foundation

This document describes the Clean Architecture skeleton established for the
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
| minSdk / targetSdk   | 26 / 36                                                      |
| compileSdk           | 37                                                           |

> **Note:** `compileSdk` was raised from 36.1 to 37 (approved) because pinned
> dependencies (`core-ktx:1.19.0`, `lifecycle:2.11.0`) require it.
> `kotlinx-serialization` was added (approved) solely to enable the Navigation
> Compose type-safe route API.

## Layered Architecture

The codebase follows a unidirectional, clean architecture split into layers.
At Milestone 0 only the **skeleton** exists: every layer package is in place,
but `data/`, `domain/`, `core/model`, and `core/util` are empty reserved
packages (kept on disk via `.gitkeep`) to be filled by later milestones.

```
com.smritilens.re_lens
├── core/                     # Cross-cutting concerns, no business logic
│   ├── common/               # Constants (shared app-wide values)
│   ├── model/                # RESERVED — immutable domain models (M1+)
│   ├── util/                 # RESERVED — extension helpers (M1+)
│   └── ui/
│       ├── components/       # AppTopBar, AppScaffold (reusable UI)
│       └── theme/            # Color, Theme, Type (Material 3 theming)
│
├── data/                     # RESERVED — Room/persistence + repo impls (M2+)
│
├── domain/
│   ├── repository/           # RESERVED — repository contracts (M2+)
│   └── usecase/              # RESERVED — use cases (M2+)
│
├── feature/                  # One package per app feature
│   ├── splash/               # 2 s delay, then auto-navigates to Home
│   ├── onboarding/           # Placeholder screen
│   ├── home/                 # Hub with buttons to every other feature
│   ├── people/               # Placeholder screen
│   ├── camera/               # Placeholder screen
│   ├── conversation/         # Placeholder screen
│   ├── memory/               # Placeholder screen
│   ├── reminders/            # Placeholder screen
│   ├── emergency/            # Placeholder screen
│   └── settings/             # Placeholder screen
│
├── navigation/               # App-level NavHost + @Serializable routes
├── di/                       # RESERVED — Hilt modules (M2+)
├── MainActivity.kt           # @AndroidEntryPoint; hosts MemoryAssistantApp()
├── MemoryAssistantApp.kt     # Root composable: theme + nav graph
└── MemoryAssistantApplication.kt  # @HiltAndroidApp entry point
```

### Dependency Rule

- `feature` → `navigation` → `core/ui` (+ `core/common`)
- `navigation` depends on `feature` modules to register destinations
- `core` has no dependencies on any other layer
- `data`, `domain`, `di` are reserved and currently empty

## Feature Module Shape

Every feature follows the same shape:

```
feature/<name>/
├── <Name>Screen.kt       # @Composable placeholder ("<Name> Screen")
├── <Name>ViewModel.kt    # @HiltViewModel exposing StateFlow<UiState> only
├── <Name>UiState.kt      # Sealed interface UI state holder
└── <Name>Navigation.kt   # NavGraphBuilder extension registering the route
```

| Feature      | Route           | Notes                                   |
| ------------ | --------------- | --------------------------------------- |
| splash       | `SplashRoute`   | 2 s delay → Home (ViewModel is wired)   |
| onboarding   | `OnboardingRoute`| Placeholder, back to Home              |
| home         | `HomeRoute`     | Hub: buttons to all other features      |
| people       | `PeopleRoute`   | Placeholder, back to Home               |
| camera       | `CameraRoute`   | Placeholder, back to Home               |
| conversation | `ConversationRoute`| Placeholder, back to Home             |
| memory       | `MemoryRoute`   | Placeholder, back to Home               |
| reminders    | `RemindersRoute`| Placeholder, back to Home               |
| emergency    | `EmergencyRoute`| Placeholder, back to Home               |
| settings     | `SettingsRoute` | Placeholder, back to Home               |

All routes are `@Serializable data object`s in `navigation/NavRoutes.kt`, giving
compile-time-safe navigation via `composable<Route>` / `navigate(Route)` /
`popUpTo<Route>`.

> Per Milestone 0 scope, screens render a placeholder ("Camera Screen", etc.)
> with **no functionality** and no business logic. Only `SplashViewModel`
> drives navigation (auto-advance). The other `@HiltViewModel`s are present as
> the required per-feature skeleton and will be wired to their screens as each
> feature gains real state in later milestones.

## Navigation

- `navigation/NavRoutes.kt` — the ten `@Serializable` route objects.
- `navigation/AppNavHost.kt` — root `NavHost`; start destination is `SplashRoute`.
  Each feature registers a single destination via its `NavGraphBuilder` extension.

### Launch flow

```
splash ──(2s)──► home ──► onboarding / people / camera / conversation /
                          memory / reminders / emergency / settings
```

Home is the navigation hub, so every placeholder screen is reachable in one
tap, satisfying the "all placeholders reachable" verification criterion. Each
feature screen provides a "Back" affordance (via `AppTopBar`) that pops the
back stack.

## Shared UI (`core/ui`)

- `components/AppTopBar` — Material 3 centered top app bar with an optional
  back action.
- `components/AppScaffold` — standard scaffold (top bar + content box) used by
  every screen so all placeholders share identical chrome and insets handling.
- `theme/` — `RElensTheme` (dynamic color on Android 12+, light/dark schemes),
  `Color`, `Typography`.

## Dependency Injection

- `MemoryAssistantApplication` — `@HiltAndroidApp`
- `MainActivity` — `@AndroidEntryPoint`
- Manifest: `<application android:name=".MemoryAssistantApplication" .../>`
- Every feature ships a `@HiltViewModel` (`hiltViewModel()` ready); `SplashViewModel`
  is wired today. No Hilt modules are needed yet (`di/` reserved).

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
`OldTargetApi`, `UseTomlInstead`) — versions are pinned per task rules and the
version catalog is off-limits.

> Runtime smoke test (app launches, splash advances to Home, all screens
> reachable) requires a connected device or emulator — none was available in
> this environment.

## Rules Observed

- Only `app/build.gradle.kts`, Kotlin sources, `AndroidManifest.xml`, and
  `docs/` were changed.
- `gradle-wrapper.properties`, `settings.gradle.kts`, root `build.gradle.kts`,
  `libs.versions.toml`, `gradle.properties`, and Kotlin/AGP/Compose/SDK
  versions were left untouched.
- New dependency additions (kotlinx-serialization plugin + runtime, approved)
  were the only dependency changes; Room was removed from the dependency list.
- No TODOs, no fake implementations, no commented-out code.
- Reserved packages (`data/`, `domain/repository`, `domain/usecase`,
  `core/model`, `core/util`, `di/`) are kept as empty directories via
  `.gitkeep` for the upcoming milestones.

## Milestone Status

- **Milestone 0 (current):** Foundation. Clean Architecture skeleton, Hilt DI,
  type-safe navigation, Material 3 theme, 10 placeholder feature modules.
  All screens display their name only.
- **Milestone 1 (future):** `core/model` + `core/util` fill-in; onboarding flow;
  Settings persistence (DataStore).
- **Milestone 2 (future):** `data/` + `domain/` + `di/` fill-in; Room persistence,
  repository contracts and implementations, use cases.
- **Milestone 3+ (future):** CameraX capture, ML Kit / FaceNet recognition,
  Vosk conversation, Gemma local AI, Reminders via WorkManager/AlarmManager,
  emergency features, wearable pairing.
