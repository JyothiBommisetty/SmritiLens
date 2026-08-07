# Face Embedding Pipeline (Task 2.4)

> Milestone 2 — Task 2.4 (Face Embedding for Aligned Faces)
>
> This task builds the production embedding pipeline that consumes the
> `AlignedFaceImage` produced by the Face Cropper (Task 2.3) and generates a
> 512-dimension FaceNet embedding. It deliberately implements **embedding
> generation only** — no recognition, no cosine similarity, no Room, no
> repositories, no persistence, no UI, no Firebase, and no business logic.

## Scope

| In scope (this task)                         | Explicitly out of scope                      |
| -------------------------------------------- | -------------------------------------------- |
| Load FaceNet model from `assets` (typed)     | Recognition / identity classification        |
| Validate the model tensor contract           | Cosine similarity / matching                 |
| Convert `AlignedFaceImage` → model tensor    | Room / repositories / persistence            |
| Run TFLite inference, measure its time       | UI / Firebase                                |
| Return an immutable `FaceEmbedding`          | Business logic around the embedding          |

## New components (`core/vision`)

| Component | Responsibility |
| --------- | -------------- |
| `FaceEmbeddingEngine` (interface) | `suspend embed(AlignedFaceImage): FaceEmbeddingResult`; the embedding boundary. No repository/recognition/UI knowledge. |
| `TFLiteFaceEmbeddingEngine` | TFLite implementation: validates the aligned bitmap, builds the input tensor, runs inference on `Dispatchers.Default`, reuses buffers, measures inference time. `@Singleton` via `di/VisionModule`. |
| `FaceModelLoader` | Owns the single `Interpreter` for `assets/face_embedding.tflite` (lazy, once, `@Singleton`). Validates tensor shapes up front. Typed `ModelNotAvailableError` when the asset is absent. |
| `FaceEmbeddingException` | Typed failures: `MODEL_NOT_AVAILABLE`, `MODEL_LOAD_FAILURE`, `INVALID_INPUT`, `INVALID_TENSOR_SHAPE`, `INVALID_OUTPUT_LENGTH`, `INFERENCE_FAILURE`. |
| `model/FaceEmbedding` | `embedding: FloatArray`, `vectorSize`, `inferenceTimeMillis`, `modelVersion`. Only produced by real inference — never fabricated. |
| `model/FaceEmbeddingResult` | `embedding` + `modelInputSize`. |

The engine and loader are bound in `di/VisionModule` (alongside the Face
Cropper), keeping the aligned-face pipeline self-contained: `core/vision` no
longer imports anything from `core/ai`.

## Model loading lifecycle

- `FaceModelLoader` is a `@Singleton`. The first `interpreterOrNull()` /
  `requireInterpreter()` call loads `face_embedding.tflite` from `assets` once;
  every later call returns the cached interpreter. The model is **never
  reloaded per call**.
- The model asset is **optional at build time** (only
  `assets/face_embedding.tflite.README` is committed). When the asset is
  absent:
  - `isModelAvailable()` → `false`
  - `interpreterOrNull()` → `null`
  - `requireInterpreter()` → throws `FaceEmbeddingException(MODEL_NOT_AVAILABLE)`
- A corrupt/malformed model throws `MODEL_LOAD_FAILURE`; a model whose tensors
  violate the FaceNet contract throws `INVALID_TENSOR_SHAPE`.
- `close()` frees the native interpreter (process-lifetime management only).

## Tensor preparation

Input contract (standard MobileNet-style FaceNet):

- **Input shape:** `[1, 160, 160, 3]`, dtype `FLOAT32`.
- **Channel order:** RGB interleaved.
- **Normalization:** `(pixel - 127.5) / 128.0`, mapping each channel to `[-1, 1]`.
- **Output shape:** `[1, D]` with `D = 512` (the embedding), dtype `FLOAT32`.

The `AlignedFaceImage` from Task 2.3 is already a square, upright, un-mirrored,
`ARGB_8888` bitmap sized exactly `160×160` (`FaceModelLoader.INPUT_SIZE`), so
no rescaling is needed here. The engine validates this up front and rejects
anything else with `INVALID_INPUT` (recycled bitmap, wrong size, wrong config).

Steps inside `TFLiteFaceEmbeddingEngine.embed`:

1. Validate the `AlignedFaceImage` bitmap (recycled / size / config).
2. `requireInterpreter()` — load once, cache forever, typed error if absent.
3. `bitmap.getPixels(...)` into a reused `IntArray` scratch buffer.
4. Interleave RGB and write `(value / 127.5f) - 1f` floats into the reused
   direct `ByteBuffer` input (position reset via `rewind()`).
5. `interpreter.run(input, output)` inside a `synchronized` block (the
   interpreter is shared; concurrent calls are serialized) on
   `Dispatchers.Default` — never on the main thread.
6. Time only the `run()` call (`System.nanoTime()`) into
   `inferenceTimeMillis`.
7. Read the output floats; if the length is not `OUTPUT_DIMENSION`, throw
   `INVALID_OUTPUT_LENGTH` (never return a partial vector).
8. Return an immutable `FaceEmbeddingResult`.

## Performance

- The input `ByteBuffer`, output `ByteBuffer`, and pixel scratch `IntArray` are
  allocated once per engine instance and **reused across calls** (no per-call
  tensor allocation).
- Only the produced `FloatArray` is allocated per call (it must outlive the
  engine's reused output buffer).
- Model load happens once per process; inference runs off the main thread.
- Each call reports its own measured inference time.

## Error model

| Situation | Result |
| --------- | ------ |
| Model asset missing | `MODEL_NOT_AVAILABLE` |
| Model asset corrupt/malformed | `MODEL_LOAD_FAILURE` |
| Aligned bitmap recycled / wrong size / wrong config | `INVALID_INPUT` |
| Tensor shapes violate the FaceNet contract | `INVALID_TENSOR_SHAPE` |
| Output vector length is not 512 | `INVALID_OUTPUT_LENGTH` |
| `interpreter.run` throws at runtime | `INFERENCE_FAILURE` |

No failure path fabricates an embedding — a result only exists when real model
inference produced one.

## Future: cosine similarity integration

This engine is the foundation for matching. A later task can:

1. Obtain the query embedding via `FaceEmbeddingEngine.embed(...)`.
2. Compare it against stored embeddings with the cosine-similarity engine
   (Task 2.5 — `docs/cosine_similarity.md`): `similarity = (a · b) / (||a|| · ||b||)`.
3. Decide identity with a threshold and return ranked candidates — this is now
   the **recognition engine** (Task 2.6 — `docs/recognition_engine.md`), which
   consumes this engine and the comparator through repositories only.

The aligned-face embedding pipeline described here feeds `RecognitionEngine`
directly; persistence of unknown people is a later milestone.

Embeddings produced here are identical in semantics to the 512-dim FaceNet
vectors the `core/ai` snapshot-path pipeline produces, but this pipeline is the
one wired for aligned faces: `AlignedFaceImage → embed → FaceEmbedding`.
