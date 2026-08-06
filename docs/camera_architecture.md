# RElens — Camera Architecture

> AI-Powered Wearable Memory Assistance System
> Milestone 2 — Task 2.1A (Camera Infrastructure) & Task 2.1B (Wizard Integration)

This document describes the camera foundation: the CameraX preview pipeline,
permission flow, and the controller abstraction that keeps CameraX out of the
UI layer. It also outlines where ML Kit detection and the ImageAnalysis
pipeline will plug in later.

## Scope

Task 2.1A implements **preview only**:

- CameraX dependencies (core, camera2 backend, lifecycle, view)
- Runtime camera permission handling
- Lifecycle-aware camera binding
- `CameraPreviewScreen` with `PreviewView`
- Loading / permission / unavailable / preview states
- `CameraController` abstraction that encapsulates CameraX

Task 2.1B wires the face registration wizard to the camera screen:

- Each wizard `CaptureStep` navigates to `CameraPreviewScreen` passing the
  required angle (`CameraRoute(angle: String?)`).
- A placeholder "Capture {angle}" button returns to the wizard step without
  saving anything.

Not included (by design): image analysis, ML Kit, face detection, bitmap
processing, image saving, and AI.

## Dependencies

Added to `gradle/libs.versions.toml` (version `1.6.1`, latest stable) and
referenced from `app/build.gradle.kts`:

| Artifact                    | Role                                |
| --------------------------- | ----------------------------------- |
| `androidx.camera:camera-core`      | CameraX core abstractions    |
| `androidx.camera:camera-camera2`   | Camera2 backend              |
| `androidx.camera:camera-lifecycle` | `ProcessCameraProvider`, `bindToLifecycle` |
| `androidx.camera:camera-view`      | `PreviewView`                |

No existing dependency versions were changed. No ML Kit, image analysis, video,
or extensions artifacts were added. The manifest declares the `CAMERA`
permission plus `uses-feature android.hardware.camera.any` (required `false` so
cameraless devices can still install the app).

## Architecture

```
CameraPreviewScreen (Compose)
        │  uiState: StateFlow<CameraUiState>
        ▼
CameraViewModel  ──►  CameraController (interface)
                           │
                           ▼
                  CameraControllerImpl (CameraX)
                           │
                 ProcessCameraProvider.bindToLifecycle(...)
```

- **`CameraController`** — interface in `feature/camera`. The only boundary
  through which the UI talks to the camera. The ViewModel and screen never
  reference CameraX classes such as `ProcessCameraProvider`, `Preview`, or
  `CameraSelector`.
- **`CameraControllerImpl`** — `@Singleton`, injected via Hilt
  (`di/CameraModule`). Owns `ProcessCameraProvider` lookup, builds the
  `Preview` use case, binds it to a `LifecycleOwner`, and renders into a
  `PreviewView`.
- **`CameraViewModel`** — `@HiltViewModel`. Computes the current state from
  permission + hardware availability and relays bind outcomes. It never calls
  a CameraX API directly.

This keeps CameraX contained in one class, making the future swap from
preview-only to preview + analysis a localized change.

## States

`CameraUiState` is a sealed interface with four states:

| State                  | Meaning                                             |
| ---------------------- | --------------------------------------------------- |
| `PermissionRequired`   | CAMERA permission not granted; screen shows a prompt |
| `LoadingCamera`        | Permission granted; provider/preview being prepared |
| `CameraPreview`        | Preview use case bound; `PreviewView` is live       |
| `CameraUnavailable`    | No camera hardware, or binding failed               |

Transition flow:

```
PermissionRequired ──grant──► LoadingCamera ──bound──► CameraPreview
                                     │ fail            │
                                     ▼                 ▼
                               CameraUnavailable ◄─────┘
```

- On `PermissionRequired` the screen uses
  `rememberLauncherForActivityResult(RequestPermission())` and re-evaluates on
  the result.
- On `LoadingCamera` the screen binds the preview (the `LaunchedEffect` keyed
  on the state), and the controller reports `onBound`/`onError`.
- On `CameraUnavailable` a message and Back affordance are shown.

## Camera lifecycle

CameraX's `ProcessCameraProvider.bindToLifecycle(lifecycleOwner, selector,
useCases)` wires the camera to the owner's lifecycle automatically:

- **onStart / RESUMED** → camera opens and preview streams.
- **onStop** → camera stops and is released for other apps.
- **onDestroy** → provider unbinds use cases.
- Screen exit calls `controller.unbind()` (via `ViewModel.onCleared()`) as an
  explicit release so the camera is freed even if the owner outlives the
  screen.

The `Preview` use case sets its `SurfaceProvider` to the `PreviewView`'s
surface provider; `unbindAll()` is called before each bind so re-entering the
screen never stacks stale use cases.

## Controller responsibilities

`CameraController`/`CameraControllerImpl` are responsible for:

1. **Permission check** — `isPermissionGranted()` via `ContextCompat`.
2. **Availability check** — `isCameraAvailable()` via
   `PackageManager.FEATURE_CAMERA_ANY`.
3. **Lifecycle-aware binding** — build `Preview`, `bindToLifecycle` with
   `DEFAULT_BACK_CAMERA`, attach the surface provider.
4. **Lifecycle/release hygiene** — `unbind()` on exit; `unbindAll()` before
   each bind.
5. **Failure surfacing** — binding exceptions become `CameraUnavailable`.

The controller intentionally does **not** do any frame processing or capture.

## Future: ML Kit integration

Face detection will layer on top of this foundation without changing the
preview path:

- Add `com.google.mlkit:vision-face-detection` and
  `androidx.camera:camera-mlkit-vision` (when ML Kit support is stable in the
  project's CameraX version).
- Attach an `ImageAnalysis` use case alongside `Preview` in the same
  `bindToLifecycle` call.
- Feed detected faces into the `core/ai` `FaceRecognitionEngine` contract
  (Milestone 0.3) rather than hard-coding ML Kit in the feature layer.

The UI/ViewModel boundary is already prepared: capture/intent actions will live
on `CameraViewModel`/`CameraController` while ML Kit stays behind the
controller, consistent with the existing AI-abstraction rules.

## Future: ImageAnalysis pipeline

When analysis is added, `CameraControllerImpl.bindPreview` will build a second
use case:

```kotlin
val analysis = ImageAnalysis.Builder()
    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
    .build()
    .apply { setAnalyzer(executor, analyzer) }

provider.bindToLifecycle(
    lifecycleOwner,
    CameraSelector.DEFAULT_BACK_CAMERA,
    preview,
    analysis
)
```

- `STRATEGY_KEEP_ONLY_LATEST` avoids backpressure stalls and drops frames the
  analyzer cannot keep up with.
- The analyzer (face detector / embedding extractor) is injected into the
  controller so CameraX wiring and AI remain decoupled.
- `ImageProxy` frames are closed immediately after use to recycle buffers.
