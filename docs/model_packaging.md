# Model Packaging — SmritiLens (RElens)

How to provide the three on-device AI models. Every model is **optional at build
time**: none is bundled with the repository. When a model is absent, the app
still builds and runs — the affected feature degrades to a typed, user-facing
"model not available" error instead of crashing or fabricating results.

The authoritative source for every path, file name and failure type is the
loader code referenced below; this document is a packaging guide over it.

---

## 1. Face recognition — `face_embedding.tflite`

| | |
|---|---|
| **Format** | TensorFlow Lite `.tflite` (FlatBuffers) |
| **Contract** | Input `[1, 160, 160, 3]` `FLOAT32`, pixels normalized to `[-1, 1]` (RGB); output a flat `float[512]` embedding |
| **Model family** | FaceNet-style (MobileNet-ish backbone) producing 512-d embeddings |
| **Bundled location** | `app/src/main/assets/face_embedding.tflite` |
| **Runtime location** | `filesDir/face_embedding.tflite` (see discrepancy note below) |
| **Model version** | `"1.0"` (stamped on every produced `FaceEmbedding`) |
| **Loaders** | `core/vision/FaceModelLoader.kt`, `core/ai/impl/FaceModelLoader.kt` |

### How it is consumed
- **Registration captures** (`CameraViewModel`) embed through the `core/ai`
  stack (`core/ai/impl/TFLiteFaceEmbeddingEngine` → `core/ai/impl/FaceModelLoader`).
  Resolution is **`filesDir/face_embedding.tflite` first, then `assets/`** (an
  asset is copied out atomically — `.tmp` + rename — and never overwrites an
  existing runtime file). A zero-length runtime file is treated as absent.
- **"Who Is This?" recognition** (`RecognitionEngineImpl` → `core/vision/
  TFLiteFaceEmbeddingEngine`) embeds through the `core/vision` stack
  (`core/vision/FaceModelLoader`), which resolves **from `assets/` only** and
  memory-maps the asset. It additionally validates the tensor contract up front
  (FLOAT32, `[1,160,160,3]`, 512-d output) and rejects mismatched models as
  `INVALID_TENSOR_SHAPE`.
- **Provisioning status** (`core/provisioning/ModelStatusProvider`) reports the
  face model as configured when either location is non-empty, using the
  `core/ai/impl` loader's file names.

### Absent-model behavior
`requireInterpreter()` throws `FaceEmbeddingException(MODEL_NOT_AVAILABLE)`
with the message *"FaceNet model is not available. Add `face_embedding.tflite`
to assets."* A corrupt/malformed asset is a distinct
`MODEL_LOAD_FAILURE`; a wrong tensor shape is `INVALID_TENSOR_SHAPE`.

### Packaging steps
1. Export/train a FaceNet model that accepts `[1,160,160,3]` FLOAT32 input in
   `[-1,1]` and emits a 512-element output vector.
2. Place it at `app/src/main/assets/face_embedding.tflite`. No manifest,
   gradle or build change is needed — `assets/` is packed automatically.

> **Known discrepancy.** Provisioning status and the registration path accept
> `filesDir/face_embedding.tflite`, but the recognition path reads `assets/`
> only. A model placed **only** under `filesDir` will report "configured" yet
> still fail recognition with `MODEL_NOT_AVAILABLE`. Bundling under `assets/`
> satisfies all three consumers; aligning the `core/vision` loader to the
> filesDir-first resolution used everywhere else is tracked separately.

---

## 2. Conversation summaries — `gemma_model.gguf`

| | |
|---|---|
| **Format** | Gemma `.gguf` (GGUF) run through the MediaPipe **GenAI** `LlmInference` task |
| **Parameters** | `maxTokens = 1024` (input + output), `topK = 64` |
| **Bundled location** | `app/src/main/assets/gemma_model.gguf` |
| **Runtime location** | `filesDir/gemma_model.gguf` |
| **Model version** | `"gemma-gguf"` |
| **Loader** | `core/memory/SummaryModelLoader.kt` (implements `SummaryModelSource`) |

### Resolution order (loader-level)
1. `filesDir/gemma_model.gguf` if present (runtime download / copy target).
2. `assets/gemma_model.gguf` otherwise — streamed out to `filesDir` atomically
   (`.tmp` sibling + rename) and never overwritten once a runtime file exists.

`LlmInference.createFromOptions` is called exactly once (synchronized) and the
instance is cached for the process lifetime.

### Absent-model behavior
`requireLlm()` throws `SummarizationException(MODEL_NOT_AVAILABLE)` with the
message *"Gemma model is not available. Add `gemma_model.gguf` to assets or
place a model at `gemma_model.gguf`."* A corrupt file is
`MODEL_LOAD_FAILURE`.

### Packaging steps
1. Obtain a Gemma GGUF quantized file supported by the MediaPipe GenAI
   `LlmInference` task (same task-format as the stock Gemma runner).
2. Either bundle it at `app/src/main/assets/gemma_model.gguf`, or copy it to
   `filesDir/gemma_model.gguf` at runtime (e.g. a one-time download inside the
   app's own provisioning flow).

> Disk note: Gemma GGUF files are hundreds of MB to multiple GB. Bundling in
> `assets/` increases APK size by that amount; the runtime-copy path avoids
> bloating the APK. Because backups are disabled (`allowBackup="false"`, Task
> 5.27), a runtime-copied model stays strictly on-device.

---

## 3. Speech recognition — `vosk-model-en-us`

| | |
|---|---|
| **Format** | Vosk model **directory tree** (not a single file) |
| **Sample rate** | 16 kHz (`AudioConfiguration.SAMPLE_RATE_HZ`) |
| **Bundled location** | `app/src/main/assets/vosk-model-en-us/` |
| **Runtime location** | `filesDir/vosk-model/` |
| **Loader** | `core/speech/SpeechModelLoader.kt` (implements `SpeechModelSource`) |

### Resolution order (loader-level)
1. `filesDir/vosk-model/` if it is a directory (runtime download target).
2. `assets/vosk-model-en-us/` otherwise — copied out to `filesDir/vosk-model`
   **recursively and atomically** (a `.tmp` sibling tree is published by
   rename, so a crash mid-copy never leaves a partial directory that looks
   installed). The target is never overwritten once a model exists there.

`org.vosk.Model(directory)` is constructed once (lazy) and cached for the
process lifetime.

### Absent-model behavior
`requireModel()` throws `SpeechRecognitionException(MODEL_NOT_AVAILABLE)` with
the message *"Vosk model is not available. Add `vosk-model-en-us` to assets or
place a model at `vosk-model`."* A corrupt model directory is
`MODEL_LOAD_FAILURE`.

### Packaging steps
1. Download the standard Vosk English model distribution
   (`vosk-model-small-en-us-0.15` is the reference size; it is a directory
   containing `am/`, `conf/`, `graph/` and `ivector/`).
2. Either place the directory as `app/src/main/assets/vosk-model-en-us/`
   (the standard Vosk Android pattern; the whole tree is packaged), or copy it
   to `filesDir/vosk-model/` at runtime.

---

## 4. Provisioning status

`core/provisioning/ModelStatusProvider.snapshot()` reports a
`ModelStatusItem` for each model (`speech`, `summary`, `face`) in a stable
order, purely from the file system plus each loader's cached native instance —
no native runtime is created just to answer a status query.

Status resolution (pure logic in `ModelStatusEvaluator`):

| Facts | Status |
|---|---|
| loaded | `READY` |
| nothing present | `MISSING` |
| present but empty file / empty dir | `INVALID` |
| present and non-empty, not loaded | `AVAILABLE` (loads lazily on first use) |

File placement is atomic in all copy paths (`core/provisioning/AtomicModelWrite`:
write to `.tmp`, rename into place) so a crash mid-copy never leaves a partial
model that would be treated as installed.

---

## 5. Cross-cutting notes

- **No model is required to build or run.** Each consumer surfaces a typed
  `*_MODEL_NOT_AVAILABLE` failure; features degrade gracefully.
- **All runtime locations are app-private** (`filesDir`), so paths must never
  appear in UI text, logs, or notification payloads (loader exception messages
  are the one deliberate exception — they tell an operator where to place a
  model, and are surfaced through safe user-facing messaging only where the
  feature already does so).
- **Backup:** with `android:allowBackup="false"` (Task 5.27), runtime-copied
  models, face captures, embeddings and the database stay on-device and are not
  uploaded to the user's Google account.
- **Related design docs:** `docs/face_embedding.md`, `docs/speech_recognition.md`,
  `docs/summarization.md` describe the consuming pipelines.
