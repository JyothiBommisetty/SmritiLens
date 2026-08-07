# RElens — Face Cropper

> AI-Powered Wearable Memory Assistance System
> Milestone 2 — Task 2.3 (Production Face Cropper)

This document describes the on-device Face Cropper that extracts a detected face
out of a camera frame and aligns it for face recognition. It builds directly on
the detection pipeline from `docs/face_detection.md` (Task 2.2): detection
produces normalized `DetectedFace` boxes, and this task turns one such box into
an upright, square, resized face image that a later FaceNet task can embed.

Task 2.3 crops and normalizes **only** — no FaceNet inference, no recognition,
no Room, no repositories, no persistence, no UI.

## Component diagram

```
┌────────────────────────────── core/vision ──────────────────────────────┐
│ FaceCropper (interface)                                                 │
│   suspend crop(imageProxy, detectedFace): FaceCropResult                │
│ FaceCropperImpl                                                         │
│   decode YUV_420_888 → ARGB_8888 · rotate upright · pad+clamp · square  │
│   · resize to FaceModelLoader.INPUT_SIZE (160)                          │
│ FaceCropException (typed: UNAVAILABLE_PIXELS · EMPTY_REGION ·           │
│   DECODE_FAILURE · INVALID_FACE · ALLOCATION_FAILURE)                   │
│ model/AlignedFaceImage (bitmap · width · height · rotationApplied ·     │
│   cropRect)                                                             │
│ model/FaceCropResult (image · sourceWidth · sourceHeight ·              │
│   rotationAppliedDegrees · sourceCropRect)                              │
└─────────────────────────────────────────────────────────────────────────┘
```

Inputs come from `core/vision/FaceDetectionEngine` (`DetectedFace` +
`BoundingBox`, normalized to the upright frame) and an `ImageProxy` from the
camera feature's `FrameAnalyzer` pipeline. The cropper itself knows nothing
about repositories, Room, recognition, FaceNet inference, or UI.

## Crop pipeline

```
ImageProxy (YUV_420_888, CameraX)
        ▼ 1. decode
ARGB_8888 bitmap (native buffer orientation, imageProxy.width × imageProxy.height)
        ▼ 2. rotate upright (Matrix.postRotate(rotationDegrees); skipped at 0°)
Upright frame (uprightWidth × uprightHeight — swapped dims when rotation % 180 != 0)
        ▼ 3. bbox → pixels
BoundingBox (0..1, upright space) → boxLeft/Top/Right/Bottom = box × upright dims
        ▼ 4. symmetric padding ≈ 20% of the largest face side, clamped to frame
Padded rect
        ▼ 5. square (side = min(max(w, h), min(frameW, frameH)), centered)
Square rect
        ▼ 6. crop + 7. resize to 160×160 (FaceModelLoader.INPUT_SIZE)
AlignedFaceImage (upright, un-mirrored, square)  ← the only surviving bitmap
```

Every intermediate bitmap (decoded frame, upright copy, square crop) is
recycled; only the final 160×160 bitmap is returned and is owned by the caller.

## Components

### `FaceCropper` (`core/vision/FaceCropper.kt`)

The cropping boundary. A suspend `crop(imageProxy, detectedFace)` that returns
`FaceCropResult`. Contract:

- Runs on a background thread (`FaceCropperImpl` uses `Dispatchers.Default`) and
  never blocks the main thread.
- Never closes the supplied `ImageProxy` — the caller owns it and its buffer
  lifecycle.
- The returned bitmap is owned by the caller (recycle when done).
- Failures are typed `FaceCropException`s, never crashes.

### `FaceCropperImpl` (`core/vision/FaceCropperImpl.kt`)

The only face-cropping implementation. Steps:

1. **Decode.** `BitmapFactory.decodeStream` cannot decode raw camera buffers, so
   the `YUV_420_888` planes are converted to an `ARGB_8888` bitmap with a
   stride-aware YUV→RGB routine (handles `rowStride` padding and `pixelStride`
   interleaving for both chroma planes). Planes follow the `YUV_420_888`
   contract (`plane[1]` = U, `plane[2]` = V); an out-of-bounds chroma index
   degrades to neutral chroma instead of crashing. Chroma-plane order varies by
   OEM and can slightly tint a crop; it does not affect geometry, so landmarks
   and alignment are unaffected.
2. **Rotate upright.** `Matrix.postRotate(rotationDegrees)` reproduces ML Kit's
   upright coordinate space; at 0° the source bitmap is reused (no extra
   allocation). For 90°/270° the output dimensions are swapped.
3. **Bbox → pixels.** The normalized box (0..1 in upright space, produced by
   `MLKitFaceDetectionEngine`) is scaled by the upright frame dimensions.
   Malformed boxes (non-finite, inverted, out of range) raise
   `INVALID_FACE`; empty frames raise `EMPTY_REGION`.
4. **Padding.** A symmetric margin of ~20% of the largest face side is added so
   the crop includes forehead/chin/hair context rather than the bare box. The
   result is clamped to the frame, so near-edge faces lose margin but never
   lose the face itself.
5. **Square.** The padded rect becomes a centered square (`side =
   min(max(w, h), min(frameW, frameH))`). If the frame is too small to hold the
   padded rect as a square, the side is capped to the frame's smaller dimension
   — an extreme case that real face boxes (roughly square) do not hit.
6. **Resize.** `Bitmap.createScaledBitmap` to `FaceModelLoader.INPUT_SIZE`
   (160×160), bilinear filtering.

### Models (`core/vision/model/`)

- `AlignedFaceImage` — the output: `bitmap` (square, upright), `width`/`height`,
  `rotationApplied` (clockwise degrees applied to reach upright), `cropRect`
  (the extracted region in upright-frame pixels).
- `FaceCropResult` — the full crop metadata: the `image` plus the upright
  `sourceWidth`/`sourceHeight` the box was normalized against, the
  `rotationAppliedDegrees`, and `sourceCropRect` (same rect as
  `image.cropRect`, for convenience).

### `FaceCropException` (`core/vision/FaceCropException.kt`)

Typed failures: `UNAVAILABLE_PIXELS` (frame already closed), `EMPTY_REGION`
(degenerate crop), `DECODE_FAILURE` (non-`YUV_420_888` or undecodable frame),
`INVALID_FACE` (malformed box), `ALLOCATION_FAILURE` (`OutOfMemoryError`
wrapped). Each carries a user-facing `message` and the root `cause` where
relevant.

## Rotation handling

CameraX reports `imageProxy.imageInfo.rotationDegrees` — the clockwise rotation
that makes the buffer upright. ML Kit's `InputImage.fromMediaImage` applies the
same rotation internally, so `DetectedFace.boundingBox` is already expressed in
the upright frame. The cropper mirrors that rotation onto the decoded bitmap
(`Matrix.postRotate`, dims swapped at 90°/270°), crops in that upright space,
and records `rotationApplied` / `rotationAppliedDegrees` on the output. The
resulting face is therefore upright **without** any additional per-patch
rotation, and the metadata lets a later consumer know exactly what was applied.

## Alignment & model contract

- The crop is **un-mirrored** (no `Matrix` flip/scale-x = -1 is applied).
- The output is square and exactly `FaceModelLoader.INPUT_SIZE` (160×160) —
  the same size `core/ai`'s `FacePreprocessor` uses for its `[1,160,160,3]`
  tensor. Referencing that constant (read-only) keeps the two in sync; the
  cropper performs no FaceNet inference and never touches the interpreter.
- Later, a FaceNet task can feed `AlignedFaceImage.bitmap` to
  `FacePreprocessor`-style normalization (`getPixels` → `[-1,1]` float buffer)
  and generate the embedding, replacing today's center-crop-only preprocessor.

## Multi-face

`FaceCropper` is single-face by design: call `crop(...)` once per
`DetectedFace` from the detector's result list. Each call allocates and recycles
its own intermediates. `trackingId` plays no role in cropping.

## Threading & memory

- All work runs inside `withContext(Dispatchers.Default)`; the main thread is
  never blocked. A full-frame decode + upright rotate + crop on a 1080p buffer
  is a one-shot operation (not per-frame), acceptable at capture time.
- Peak transient memory for a 1920×1080 frame is roughly the decoded frame +
  the upright copy + the square crop + the 160×160 output (≈20 MB worst case),
  all released except the output.
- `OutOfMemoryError` is caught at every allocation site and rethrown as a typed
  `ALLOCATION_FAILURE` instead of crashing.
- `UNAVAILABLE_PIXELS` guards against a frame whose `ImageProxy` was already
  closed by the time cropping runs.

## Future: FaceNet integration

```
ML Kit detection (Task 2.2)
        ▼  DetectedFace.boundingBox
Face Cropper (Task 2.3, this task)
        ▼  AlignedFaceImage (160×160, upright)
FaceNet embedding (core/ai, later)
        ▼
Recognition (core/ai, later)
```

The cropper is deliberately unbound to any ViewModel today; it is injectable
via `di/VisionModule.kt` so the FaceNet task can consume it without changes to
this code.

## Not included (by design)

FaceNet inference, identity recognition, Room/repositories, persistence,
image saving, UI, video, and any business logic — Task 2.3 crops and aligns
faces only.
