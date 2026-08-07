# RElens — Face Detection

> AI-Powered Wearable Memory Assistance System
> Milestone 2 — Task 2.2 (Production On-Device Face Detection)

This document describes the on-device face detection pipeline built on top of
the camera foundation (see `docs/camera_architecture.md`). It explains how
frames flow from the camera to ML Kit, how results are drawn as an overlay, how
the debug panel exposes raw detector output, and how detection will feed Face
Cropper / FaceNet recognition later.

Task 2.2 detects **faces only** — no recognition, no FaceNet, no Room, no
repositories. All of that belongs to `core/ai` in later milestones.

## Component diagram

```
┌─────────────────────────── feature/camera ───────────────────────────┐
│ CameraPreviewScreen (Compose)                                        │
│   ├─ CameraUiState (cameraStatus · detectedFaces · isFaceDetected    │
│   │                   · faceCount)                                   │
│   ├─ FaceOverlay  (green boxes, one per face)                        │
│   ├─ FaceStatusPanel ("No Face Detected" / count)                    │
│   └─ FaceDetectionDebugPanel (yaw · pitch · roll · tracking ID)      │
│        │                                                             │
│        ▼                                                             │
│ CameraViewModel                                                      │
│   ├─ CameraController (interface) ── CameraControllerImpl (CameraX)  │
│   └─ FrameAnalyzer (feature/camera/analyzer) ──► detection pipeline  │
└──────────────┬───────────────────────────────────────────────────────┘
               ▼
┌────────────────────────────── core/vision ───────────────────────────┐
│ FaceDetectionEngine (interface)                                      │
│ MLKitFaceDetectionEngine (ML Kit) — the only com.google.mlkit.* imp  │
│ model/DetectedFace · BoundingBox · FaceLandmarks · HeadPose          │
└──────────────────────────────────────────────────────────────────────┘
```

`core/vision` is deliberately isolated: `FaceDetectionEngine` knows nothing
about repositories, Room, FaceNet, recognition, or UI. It only turns a camera
frame into a `List<DetectedFace>`.

## Frame flow

```
CameraX (CameraControllerImpl, ImageAnalysis STRATEGY_KEEP_ONLY_LATEST)
        ▼
FrameAnalyzer (ImageAnalysis.Analyzer)
        │  launches detection on a background scope (Dispatchers.Default)
        │  serializes via Mutex · always closes ImageProxy in finally
        ▼
FaceDetectionEngine (interface) — suspend detect(ImageProxy): List<DetectedFace>
        ▼
MLKitFaceDetectionEngine (ML Kit, bundled model)
        │  immutable DetectedFace / BoundingBox / FaceLandmarks / HeadPose / trackingId
        ▼
CameraViewModel (onFacesDetected → CameraUiState.detectedFaces)
        ▼
CameraPreviewScreen (Compose Canvas overlay + status panel + debug panel)
```

The `RecognitionScreen` ("Who Is This?") reuses the same `FrameAnalyzer` +
`FaceDetectionEngine` pipeline for its live overlay; it holds its detected faces
in its own `detectedFaces: StateFlow<List<DetectedFace>>`.

## Components

### `FrameAnalyzer` (`feature/camera/analyzer/FrameAnalyzer.kt`)

A CameraX `ImageAnalysis.Analyzer` created by the ViewModel. It:

- Receives each `ImageProxy` from the analysis use case.
- Forwards the frame to a `FaceDetectionEngine` inside a coroutine launched on
  a dedicated background scope (`Dispatchers.Default`).
- **Processes only the latest frame** — the use case uses
  `STRATEGY_KEEP_ONLY_LATEST` (CameraX drops frames the analyzer cannot keep
  up with) and an internal `Mutex` serializes detection so frames arriving
  while one is processing are skipped, never queued.
- **Always closes the `ImageProxy`** in a `finally` block — on success, on
  failure, and on cancellation — so image buffers are recycled and no frames
  leak. If the scope is already cancelled, the frame is closed immediately.
- **Never blocks the main thread** — the analyzer body only dispatches a
  coroutine; detection runs on the background scope and ML Kit's own threads.

### `FaceDetectionEngine` (`core/vision/FaceDetectionEngine.kt`)

The boundary that keeps ML Kit out of the camera/UI layers. A suspend
`detect(imageProxy)` returns immutable `List<DetectedFace>`, plus `close()`.
The engine must not close the supplied `ImageProxy` (that is the analyzer's
job) and must not block the main thread. It has no knowledge of persistence,
identity, or UI.

### `MLKitFaceDetectionEngine` (`core/vision/MLKitFaceDetectionEngine.kt`)

The only class in the app that imports `com.google.mlkit.*`. Uses the bundled
`com.google.mlkit:face-detection:16.1.7` artifact (model ships in the APK, no
runtime download). Configured for **real-time** detection:

| Option | Value | Why |
| ------ | ----- | --- |
| `setPerformanceMode` | `PERFORMANCE_MODE_FAST` | Lowest latency for live preview. |
| `setLandmarkMode` | `LANDMARK_MODE_ALL` | Eyes / nose / mouth / cheeks / ears reported; the capture validator depends on the core landmarks. |
| `setClassificationMode` | `CLASSIFICATION_MODE_NONE` | No smile / eye-open classification needed for detection. |

It converts ML Kit's `Face` objects into the immutable `core/vision/model`
types, normalizing coordinates to the 0..1 range relative to the upright
(rotation-corrected) frame so the UI is independent of buffer resolution. Head
pose maps to ML Kit's Euler angles (`X` → pitch, `Y` → yaw, `Z` → roll), and
ML Kit's per-session `trackingId` is propagated so the UI can keep a stable
identity per face within a session. Multiple faces are fully supported.

### Models (`core/vision/model/`)

- `DetectedFace` — one detected face: `BoundingBox` + `FaceLandmarks` +
  `HeadPose` + `trackingId: Int?`.
- `BoundingBox` — normalized `left/top/right/bottom` (0..1).
- `FaceLandmarks` — nullable, normalized landmark points (eyes, nose, mouth,
  cheeks, ears).
- `HeadPose` — `yawDegrees`, `pitchDegrees`, `rollDegrees`.

All are immutable data classes with no behavior — detection output only. They
are shared by the camera and recognition features.

## UI (`CameraPreviewScreen`)

- **Live preview** — `PreviewView` bound via `CameraController`.
- **Green rectangle** around each detected face, drawn with a Compose `Canvas`
  over the `PreviewView`. Normalized coordinates are scaled to the view size;
  one rectangle is drawn per `DetectedFace` (multi-face support).
- **Status panel** (top center): `No Face Detected`, or `Face Detected` plus
  the face count ("1 face" / "N faces").
- **Debug panel** (top end): one line per detected face with **Yaw, Pitch,
  Roll, and Tracking ID**. This panel is a single isolated composable
  (`FaceDetectionDebugPanel`) called once from `PreviewContent` — deleting that
  one call removes it.

> Note: the overlay maps normalized frame coordinates linearly onto the
> `PreviewView`. Because `PreviewView` uses `FILL_CENTER` cropping, the
> rectangle can be slightly offset on screens whose aspect ratio differs from
> the camera buffer. This is acceptable for the current debug overlay; exact
> alignment can use `PreviewView`'s buffer-size transform in a later task.

## State (`CameraUiState`)

Detection results live in the UI state, not a separate overlay flow:

| Field | Meaning |
| ----- | ------- |
| `cameraStatus` | `PERMISSION_REQUIRED` / `LOADING` / `PREVIEW` / `UNAVAILABLE` |
| `detectedFaces` | Latest `List<DetectedFace>` from the analyzer |
| `isFaceDetected` | Convenience flag: `detectedFaces.isNotEmpty()` |
| `faceCount` | `detectedFaces.size` |

The ViewModel publishes results from the analyzer callback into these fields
via `onFacesDetected`. The state contains no repositories and no Room — it is
pure UI state.

## Threading & lifecycle

- Detection runs on `Dispatchers.Default` via `analyzerScope` (a
  `SupervisorJob`), created by `CameraViewModel`.
- The analyzer runs on ML Kit's own background threads; the coroutine suspends
  until the `Task` completes, so the main thread is never blocked.
- `CameraViewModel.onCleared()` cancels the analyzer scope, closes the engine,
  and unbinds the camera — no threads, frames, or detectors outlive the screen.
- Each ViewModel gets its own `MLKitFaceDetectionEngine` (unscoped in Hilt),
  so `close()` on screen exit is safe and leak-free.

## Performance considerations

- `STRATEGY_KEEP_ONLY_LATEST` + the `Mutex` means detection throughput is
  decoupled from camera frame rate: slow frames are dropped, never backlogged.
- No bitmap allocations: the analyzer feeds the raw `ImageProxy` (via
  `InputImage.fromMediaImage`) straight to ML Kit; the engine only emits
  normalized primitives.
- `PERFORMANCE_MODE_FAST` trades a little accuracy for latency, which is the
  right trade for a live overlay.
- Every `ImageProxy` is closed exactly once (analyzer `finally`), so the camera
  buffer pool never exhausts.
- Face count / box drawing scale with the number of detected faces (typically
  1–3 in practice); no per-frame allocation churn on the UI side.

## Dependency

Added to `gradle/libs.versions.toml` (no existing versions changed) and
referenced from `app/build.gradle.kts`:

| Artifact                            | Role                                  |
| ----------------------------------- | ------------------------------------- |
| `androidx.camera:camera-core`       | `ImageAnalysis` use case (declared explicitly; was transitive) |
| `com.google.mlkit:face-detection:16.1.7` | On-device face detection (bundled model) |

## Next: Face Cropper → FaceNet

The `DetectedFace.boundingBox` (normalized to the upright frame) is the exact
input the **Face Cropper** (Task 2.3, `docs/face_cropper.md`) consumes: it
crops the upright frame region defined by the box, makes it square, and resizes
it to the FaceNet input size. That aligned face will then feed the `core/ai`
`FaceEmbeddingEngine` (FaceNet) for embedding generation and, in turn,
`FaceRecognitionEngine` for identity matching. Because detection is already
isolated behind `FaceDetectionEngine`, cropping and recognition are added
**downstream of this task** without touching the preview path, the analyzer, or
`CameraController`.

```
ML Kit detection (Task 2.2, this task)
        ▼  DetectedFace.boundingBox
Face Cropper (Task 2.3, core/vision)
        ▼  AlignedFaceImage (160×160, upright)
FaceNet embedding (core/ai)
        ▼
Recognition (core/ai)
```

## Not included (by design)

FaceNet embeddings, identity recognition, face cropping (Task 2.3 —
`docs/face_cropper.md`), Room/repositories, Firebase, image capture, image
saving, video, and any business logic — Task 2.2 detects faces only.
