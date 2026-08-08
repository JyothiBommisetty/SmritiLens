# Speech Recognition Engine (Task 3.2)

> Milestone 3 — Task 3.2 (Speech Recognition Engine)
>
> This task converts **PCM audio into text only**. It performs no conversation
> management, no summarization, no keyword extraction, no memory creation, and
> touches no Room / repositories. It is the Vosk-backed consumer of the Task
> 3.1 audio capture pipeline.

## Scope

| In scope (this task)                               | Explicitly out of scope |
| -------------------------------------------------- | ----------------------- |
| Consume `Flow<PCMChunk>` (16 kHz mono PCM-16)      | Conversation sessions   |
| Feed audio into Vosk, emit partial + final text    | Gemma / summarization   |
| Load the Vosk model once, typed `MODEL_NOT_AVAILABLE` | Keyword extraction    |
| Reuse the recognizer, no main-thread work          | Memory creation         |
|                                                    | Room / repositories     |
|                                                    | UI business logic       |

## Architecture (`core/speech`)

| Component | Responsibility |
| --------- | -------------- |
| `SpeechRecognitionEngine` (interface) | `recognize(audio: Flow<PCMChunk>): Flow<SpeechRecognitionResult>`. |
| `VoskSpeechRecognitionEngine` | Vosk-backed engine; subscribes to the chunk flow, feeds each chunk into a reused `org.vosk.Recognizer`, emits partials + finals; serialized sessions; runs on `Dispatchers.Default`. `@Singleton` via `di/SpeechModule`. |
| `SpeechModelLoader` | Loads the Vosk `Model` once (lazy) from `filesDir/vosk-model` or recursively from `assets/vosk-model-en-us`; typed `MODEL_LOAD_FAILURE` on corruption. `@Singleton`. |
| `SpeechModelSource` | Small interface over the loader so the engine is pure-JVM testable. |
| `SpeechTranscript` | `text`, `isPartial`, `confidence: Float?`, `timestamp`. |
| `SpeechRecognitionResult` | `Partial` / `Final` / `Error` (typed `SpeechRecognitionException`). |
| `SpeechRecognitionException` | Typed: `MODEL_NOT_AVAILABLE`, `MODEL_LOAD_FAILURE`, `INFERENCE_FAILURE`. |

The pipeline deliberately mirrors the Task 3.1 split: the **recorder** owns
`Flow<PCMChunk>` capture; the **engine** owns `Flow<PCMChunk>` → text. Neither
knows about the other's UI or storage concerns.

## PCM flow

```
AudioRecorder.audioStream: Flow<PCMChunk>          (feature/conversation/audio, Task 3.1)
  │  16 kHz | mono | PCM 16-bit | 256 ms chunks
  ▼
VoskSpeechRecognitionEngine.recognize(audio)        (core/speech, Task 3.2)
  │  per chunk: Recognizer.acceptWaveForm(samples, size)
  ├─ true  → Final  (getResult, per completed utterance)
  └─ false → Partial(getPartialResult, live hypothesis)
  │  end of stream → Final (getFinalResult)
  ▼
Flow<SpeechRecognitionResult>   → future ConversationController (Task 3.3+)
```

- Chunks are fed straight into Vosk as they arrive — **no buffering outside
  the engine** (Vosk buffers internally).
- A partial is emitted only when its text is non-blank and has changed since
  the last partial, avoiding duplicate/empty emissions.
- Every utterance boundary (`acceptWaveForm == true`) produces a `Final`; the
  stream always ends with one end-of-stream `Final` (empty text for silence).
- `SpeechTranscript.timestamp` is the wall-clock time the transcript was
  produced.

## Recognizer lifecycle

- The `Model` is loaded **once** by `SpeechModelLoader` and cached for the
  process lifetime (`modelOrNull()` → cached; `requireModel()` throws a typed
  `MODEL_NOT_AVAILABLE` when absent).
- The `Recognizer` is created **once** (on first session) and **reused**;
  `Recognizer.reset()` clears it before each session. `setWords(true)` is
  enabled so final results carry per-word confidence.
- Sessions are serialized by a `Mutex` (the shared `Recognizer` is not
  thread-safe); the whole session runs on `Dispatchers.Default` via `flowOn`,
  so no Vosk call ever touches the main thread.
- Errors never throw out of the flow: missing model, recognizer-init failure,
  or a runtime inference failure are emitted as
  `SpeechRecognitionResult.Error` with a typed `SpeechRecognitionException`,
  then the stream completes.

## Partial vs final results

| Result | When | `isPartial` | `confidence` |
| ------ | ---- | ----------- | ------------ |
| `Partial` | Between utterance boundaries, live hypothesis | `true` | always `null` |
| `Final` | Utterance completed (`acceptWaveForm == true`) or end of stream | `false` | average of Vosk per-word `conf` when present, else `null` |

A UI would typically render partials as live captioning and swap the last
partial for the `Final` on each utterance boundary.

## ConversationController integration (Task 3.3)

```
AudioCaptureViewModel.stopRecording()        → recorder emits final chunks
AudioRecorder.audioStream: Flow<PCMChunk>    ─┐
                                            ▼
ConversationSession (Task 3.3, feature/conversation/session)
  speechRecognitionEngine.recognize(recorder.audioStream)  → Flow<SpeechRecognitionResult>
  → forwards partials + finals → Flow<SpeechTranscript>
  → ConversationController assembles liveTranscript for the capture screen
  → future: full transcript → Gemma summarization → keyword extraction → MemoryEntity
```

The engine is intentionally a **pure text producer**: the Task 3.3
`ConversationSession` wires capture → recognition, and the future controller
owns whatever aggregation or persistence Milestone 3 later requires. No change
to `SpeechRecognitionEngine` was needed. See `docs/conversation_session.md`.

## Testing

Pure-JVM tests (`VoskSpeechRecognitionEngineTest`) drive the engine through
internal seams (`sessionFactory`, `flowContext`, `VoskAudioRecognizer`) so no
native Vosk library is needed:

- Model unavailable → single `Error(MODEL_NOT_AVAILABLE)`.
- Empty stream → single empty `Final`, completes cleanly.
- Partial transcripts are emitted (`isPartial = true`).
- Final transcript emitted per utterance with confidence, and end-of-stream.
- Restart after stop → the recognizer factory is invoked once and the reused
  recognizer is reset per session.

## Verification

- `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` — green.
- No Room, no repositories, no summarization, no Gemma, no keyword extraction.
- No dependency changes (Vosk 0.3.75 was already a dependency).
- No `TODO` / `FIXME` markers introduced.
