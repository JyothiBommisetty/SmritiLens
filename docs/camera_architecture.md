# RElens — Camera Architecture

> AI-Powered Wearable Memory Assistance System
> Milestone 2 — Task 2.1A (Camera Infrastructure) · Task 2.1B (Wizard
> Integration) · Task 2.2 (On-Device Face Detection) · Task 2.3 (Real Capture
> + Saving)

This document describes the camera foundation: the CameraX preview pipeline,
permission flow, and the controller abstraction that keeps CameraX out of the
UI layer. Face detection built on top of this foundation is covered in
`docs/face_detection.md`.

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

Task 2.2 adds on-device face detection with ML Kit:

- An `ImageAnalysis` use case (bound alongside `Preview`) feeds frames to
  `FrameAnalyzer` (`feature/camera/analyzer`).
- `FrameAnalyzer` → `FaceDetectionEngine` → `MLKitFaceDetectionEngine`
  (both in `core/vision`) return immutable `DetectedFace` models
  (`core/vision/model`).
- Detection results live in `CameraUiState` (`detectedFaces`, `isFaceDetected`,
  `faceCount`, `cameraStatus`).
- The preview screen draws green bounding boxes, shows a face-status panel with
  the face count, and a removable debug panel with yaw / pitch / roll / tracking
  ID per face.

Task 2.3 turns the placeholder capture button into real capture + saving:

- An `ImageCapture` use case (bound with `Preview` and `ImageAnalysis`) writes
  a JPEG to the app's private storage.
- `CameraViewModel.capturePhoto` saves `face_captures/{personId}/{ANGLE}_{ts}.jpg`
  and persists a `FaceCaptureEntity` via `FaceCaptureRepository` (Room), so
  every captured photo is recorded per person per angle.
- The wizard's Capture button opens the real camera; after a successful save
  the screen pops back to the wizard step.

Not included (by design): FaceNet, identity recognition, Firebase,
video, and recognition-oriented business logic. Recognition and FaceNet
embedding generation remain in `core/ai` (Task 2.4).

## Dependencies

Added to `gradle/libs.versions.toml` and referenced from `app/build.gradle.kts`:

| Artifact                            | Role                                |
| ----------------------------------- | ----------------------------------- |
| `androidx.camera:camera-core` (1.6.1)      | CameraX core, `ImageAnalysis` |
| `androidx.camera:camera-camera2` (1.6.1)   | Camera2 backend              |
| `androidx.camera:camera-lifecycle` (1.6.1) | `ProcessCameraProvider`, `bindToLifecycle` |
| `androidx.camera:camera-view` (1.6.1)      | `PreviewView`                |
| `com.google.mlkit:face-detection` (16.1.7) | On-device face detection (bundled model, Task 2.2) |

No existing dependency versions were changed. The manifest declares the `CAMERA`
permission plus `uses-feature android.hardware.camera.any` (required `false` so
cameraless devices can still install the app).

## Architecture

```
CameraPreviewScreen (Compose)
        │  uiState: StateFlow<CameraUiState>  (cameraStatus · detectedFaces
        │                                        · isFaceDetected · faceCount)
        ▼
CameraViewModel  ──►  CameraController (interface)
        │                │
        │                ▼
        │        CameraControllerImpl (CameraX)
        │                │  bindToLifecycle(Preview, ImageAnalysis)
        │                ▼
        │      FrameAnalyzer (feature/camera/analyzer)
        │                │
        │                ▼
        │      FaceDetectionEngine (core/vision, interface)
        │                │
        │                ▼
        │      MLKitFaceDetectionEngine (core/vision, ML Kit)
        │                │  immutable DetectedFace models (core/vision/model)
        └──────────────► CameraUiState.detectedFaces
```

- **`CameraController`** — interface in `feature/camera`. The only boundary
  through which the UI talks to the camera. The ViewModel and screen never
  reference CameraX classes such as `ProcessCameraProvider`, `Preview`,
  `ImageCapture`, or `CameraSelector`.
- **`CameraControllerImpl`** — `@Singleton`, injected via Hilt
  (`di/CameraModule`). Owns `ProcessCameraProvider` lookup, builds the
  `Preview`, `ImageAnalysis` (when an analyzer is supplied) and `ImageCapture`
  use cases, binds them to a `LifecycleOwner`, and renders into a `PreviewView`.
  `captureImage(destination)` writes a JPEG to the target file and reports
  success/error on the main thread.
- **`CameraViewModel`** — `@HiltViewModel`. Computes the current state from
  permission + hardware availability, relays bind outcomes, and owns the
  face-detection analyzer scope. Detection results are folded into
  `CameraUiState` (`detectedFaces`, `isFaceDetected`, `faceCount`) by the
  analyzer callback. It never calls a CameraX API directly. `capturePhoto`
  orchestrates capture + persistence through `FaceCaptureRepository`, keeping
  Room behind the repository.
- **`FrameAnalyzer`** (`feature/camera/analyzer`) / **`FaceDetectionEngine`** /
  **`MLKitFaceDetectionEngine`** (both `core/vision`) — the detection pipeline.
  `FrameAnalyzer` is the `ImageAnalysis.Analyzer`; `MLKitFaceDetectionEngine`
  is the only class that imports `com.google.mlkit.*`. The shared models live
  in `core/vision/model`. See `docs/face_detection.md` for the full pipeline.

This keeps CameraX contained in one class and ML Kit behind the detection
engine, so the preview path and the future recognition path stay decoupled.

## States

`CameraUiState` is a single data class driven by a `cameraStatus` field (the
state no longer uses a sealed interface — the extra fields below make a shared
data class the better fit):

| Field | Meaning |
| ----- | ------- |
| `cameraStatus` | `PERMISSION_REQUIRED` / `LOADING` / `PREVIEW` / `UNAVAILABLE` |
| `detectedFaces` | Latest `List<DetectedFace>` from the analyzer |
| `isFaceDetected` | `detectedFaces.isNotEmpty()` |
| `faceCount` | `detectedFaces.size` |

`cameraStatus` values:

| State             | Meaning                                             |
| ----------------- | --------------------------------------------------- |
| `PERMISSION_REQUIRED` | CAMERA permission not granted; screen shows a prompt |
| `LOADING`         | Permission granted; provider/preview being prepared |
| `PREVIEW`         | Preview use case bound; `PreviewView` is live       |
| `UNAVAILABLE`     | No camera hardware, or binding failed               |

Transition flow:

```
PERMISSION_REQUIRED ──grant──► LOADING ──bound──► PREVIEW
                                      │ fail            │
                                      ▼                 ▼
                                UNAVAILABLE ◄───────────┘
```

- On `PERMISSION_REQUIRED` the screen uses
  `rememberLauncherForActivityResult(RequestPermission())` and re-evaluates on
  the result.
- On `LOADING` the screen binds the preview (the `LaunchedEffect` keyed on the
  state), and the controller reports `onBound`/`onError`.
- On `UNAVAILABLE` a message and Back affordance are shown.
- On `PREVIEW` the screen draws the face overlay + status panel + debug panel
  from `detectedFaces`/`faceCount`/`isFaceDetected`.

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
3. **Lifecycle-aware binding** — build `Preview`, `ImageAnalysis` (when an
   analyzer is supplied) and `ImageCapture`, `bindToLifecycle` with
   `DEFAULT_BACK_CAMERA`, attach the surface provider, and set the analyzer
   with `STRATEGY_KEEP_ONLY_LATEST`.
4. **Capture** — `captureImage(destination)` invokes
   `ImageCapture.takePicture` with `OutputFileOptions` targeting the file.
5. **Lifecycle/release hygiene** — `unbind()` on exit; `unbindAll()` before
   each bind.
6. **Failure surfacing** — binding exceptions become `UNAVAILABLE`; capture
   failures surface through `onError`.

The controller intentionally does **not** do any frame processing, detection,
or recognition — those live behind the engine and the controller's analyzer
hook. It does provide raw capture (`captureImage`) so the ViewModel can save
photos without touching CameraX.

## Face detection

Task 2.2 adds a live face-detection pipeline on top of this foundation:

- `CameraControllerImpl.bindPreview` accepts an `ImageAnalysis.Analyzer` and
  binds an `ImageAnalysis` use case (`STRATEGY_KEEP_ONLY_LATEST`) alongside the
  preview.
- `FrameAnalyzer` (the analyzer, in `feature/camera/analyzer`) forwards each
  `ImageProxy` to a `FaceDetectionEngine` on a background scope, always closes
  the frame, and never blocks the main thread.
- `MLKitFaceDetectionEngine` (ML Kit, bundled model, in `core/vision`) returns
  immutable `DetectedFace` models (in `core/vision/model`) with a normalized
  `BoundingBox`, `FaceLandmarks`, `HeadPose`, and per-session `trackingId`.
- Detection results fold into `CameraUiState` (`detectedFaces`, `isFaceDetected`,
  `faceCount`).
- `CameraPreviewScreen` draws green rectangles, shows
  `Face Detected` / `No Face Detected` plus the face count, and a removable
  debug panel with per-face Yaw / Pitch / Roll / Tracking ID.

Full pipeline, threading, and performance details: `docs/face_detection.md`.

## Real capture + saving (Task 2.3)

Task 2.3 replaces the placeholder Capture button with a real photo capture and
persists each shot so registered people accumulate their captured angles.

Capture flow:

- The wizard passes `personId` and the required angle to the camera via
  `CameraRoute(personId, captureAngle)` (was `angle: String?`).
- `CameraPreviewScreen`'s "Capture {angle}" button calls
  `CameraViewModel.capturePhoto(onCaptured, onError)`.
- `CameraViewModel` builds the destination file at
  `filesDir/face_captures/{personId}/{ANGLE}_{timestamp}.jpg`, then calls
  `CameraController.captureImage(destination, onSuccess, onError)`.
- On success it persists a `FaceCaptureEntity` (captureId, personId,
  captureAngle, imagePath, createdAt) via `FaceCaptureRepository` (Room) and
  then invokes `onCaptured` so navigation pops back to the wizard step.
- While saving, the button shows "Saving…" and is disabled; double-taps are
  guarded by an `isCapturing` flag.

Data layer:

- `FaceCaptureEntity` — new Room table `face_captures`, FK → `people`
  (`ON DELETE CASCADE`), index on `personId`, schema version bumped 1 → 2 with
  a `MIGRATION_1_2` added in `DatabaseModule`.
- `FaceCaptureDao` — `insert`, `observeByPersonId`, `deleteByPersonId`.
- `FaceCaptureRepository` / `FaceCaptureRepositoryImpl` — bound in
  `DatabaseModule`; Room is never accessed directly from the ViewModel.

The saved JPEGs are the source input that FaceNet (Task 2.4) will read to build
embeddings; recognition and embedding generation stay in `core/ai`.

## Future: FaceNet recognition

Face detection output will feed identity recognition in a later milestone:

- The `core/ai` `FaceRecognitionEngine` contract (Milestone 0.3) will accept
  detection results (cropped face regions) and compute FaceNet embeddings.
- Recognition (matching an embedding to a registered person) stays behind the
  `core/ai` contracts — never hard-coded in the feature or camera layers.
- The pipeline extends from `ML Kit → FaceNet → Recognition` without changing
  the preview path or `CameraController`.
