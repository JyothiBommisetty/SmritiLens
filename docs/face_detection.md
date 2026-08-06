# RElens — Face Detection

> AI-Powered Wearable Memory Assistance System
> Milestone 2 — Task 2.2 (On-Device Face Detection)

This document describes the on-device face detection pipeline built on top of
the camera foundation (see `docs/camera_architecture.md`). It explains how
frames flow from the camera to ML Kit, how results are drawn as an overlay, and
how detection will feed FaceNet recognition later.

## Pipeline

```
CameraX (CameraControllerImpl)
        │  ImageAnalysis (STRATEGY_KEEP_ONLY_LATEST)
        ▼
FrameAnalyzer (ImageAnalysis.Analyzer)
        │  forwards ImageProxy on a background scope
        ▼
FaceDetectionEngine (interface)
        │  suspend detect(ImageProxy): List<DetectedFace>
        ▼
MLKitFaceDetectionEngine (ML Kit)
        │  immutable DetectedFace / BoundingBox / FaceLandmarks / HeadPose
        ▼
FaceOverlayState (StateFlow<FaceOverlayState>)
        │
        ▼
CameraPreviewScreen (Compose Canvas overlay + status/pose panel)
```

### Future

```
ML Kit detection results
        ▼
FaceNet (embedding extraction, later milestone)
        ▼
Recognition (identity match, later milestone)
```

## Components

### `FrameAnalyzer` (`feature/camera/FrameAnalyzer.kt`)

A CameraX `ImageAnalysis.Analyzer` created by `CameraViewModel`. It:

- Receives each `ImageProxy` from the analysis use case.
- Forwards the frame to a `FaceDetectionEngine` inside a coroutine launched on
  a dedicated background scope (`Dispatchers.Default`).
- **Processes only the latest frame** — the use case uses
  `STRATEGY_KEEP_ONLY_LATEST` (CameraX drops frames the analyzer cannot keep
  up with) and an internal `Mutex` serializes detection so two frames are never
  processed concurrently.
- **Always closes the `ImageProxy`** in a `finally` block — on success, on
  failure, and on cancellation — so image buffers are recycled and no frames
  leak. If the scope is already cancelled, the frame is closed immediately.
- **Never blocks the main thread** — the analyzer body only dispatches a
  coroutine; detection runs on the background scope and ML Kit's own threads.

### `FaceDetectionEngine` (`feature/camera/FaceDetectionEngine.kt`)

The boundary that keeps ML Kit out of the camera/UI layers. A suspend
`detect(imageProxy)` returns immutable `List<DetectedFace>`, plus `close()`.
The engine must not close the supplied `ImageProxy` (that is the analyzer's
job) and must not block the main thread.

### `MLKitFaceDetectionEngine` (`feature/camera/MLKitFaceDetectionEngine.kt`)

The only class that imports `com.google.mlkit.*`. Uses the bundled
`com.google.mlkit:face-detection:16.1.7` artifact (model ships in the APK, no
runtime download). Options:

- `PERFORMANCE_MODE_FAST` for on-device speed.
- `LANDMARK_MODE_ALL` so eyes / nose / mouth / cheeks / ears are reported.
- `CLASSIFICATION_MODE_NONE` (no smile/eye-open classification needed yet).

It converts ML Kit's `Face` objects into the feature's immutable models,
normalizing coordinates to the 0..1 range relative to the upright
(rotation-corrected) frame, so the UI is independent of buffer resolution.
Head pose maps to ML Kit's Euler angles (`X` → pitch, `Y` → yaw, `Z` → roll).

### Models (`feature/camera/model/`)

- `DetectedFace` — one detected face: `BoundingBox` + `FaceLandmarks` + `HeadPose`.
- `BoundingBox` — normalized `left/top/right/bottom` (0..1).
- `FaceLandmarks` — nullable, normalized landmark points (eyes, nose, mouth,
  cheeks, ears).
- `HeadPose` — `yawDegrees`, `pitchDegrees`, `rollDegrees`.

All are immutable data classes with no behavior — detection output only.

### `FaceOverlayState` (`feature/camera/FaceOverlayState.kt`)

Holds the latest `List<DetectedFace>` as a `StateFlow` on the ViewModel. The
screen draws a green rectangle per face and shows a status/pose panel.

## UI (`CameraPreviewScreen`)

- **Green rectangle** around each detected face, drawn with a Compose `Canvas`
  over the `PreviewView`. Normalized coordinates are scaled to the view size.
- **Status panel** (top): `Face Detected` or `No Face Detected`.
- **Debug panel** (top, when a face is present): Head Yaw / Head Pitch /
  Head Roll in degrees.

> Note: the overlay maps normalized frame coordinates linearly onto the
> `PreviewView`. Because `PreviewView` uses `FILL_CENTER` cropping, the
> rectangle can be slightly offset on screens whose aspect ratio differs from
> the camera buffer. This is acceptable for the current debug overlay; exact
> alignment can use `PreviewView`'s buffer-size transform in a later task.

## Threading & lifecycle

- Detection runs on `Dispatchers.Default` via `analyzerScope` (a
  `SupervisorJob`), created by `CameraViewModel`.
- `CameraViewModel.onCleared()` cancels the analyzer scope, closes the engine,
  and unbinds the camera — no threads, frames, or detectors outlive the screen.
- Each `CameraViewModel` gets its own `MLKitFaceDetectionEngine` (unscoped in
  Hilt), so `close()` on screen exit is safe and leak-free.

## Dependency

Added to `gradle/libs.versions.toml` (no existing versions changed) and
referenced from `app/build.gradle.kts`:

| Artifact                            | Role                                  |
| ----------------------------------- | ------------------------------------- |
| `androidx.camera:camera-core`       | `ImageAnalysis` use case (declared explicitly; was transitive) |
| `com.google.mlkit:face-detection:16.1.7` | On-device face detection (bundled model) |

## Not included (by design)

FaceNet embeddings, identity recognition, Room/repositories, Firebase,
image capture, image saving, video, and any business logic — Task 2.2 detects
faces only.
