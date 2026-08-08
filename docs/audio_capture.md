# Audio Capture Foundation (Task 3.1)

> Milestone 3 — Task 3.1 (Audio Capture Foundation)
>
> This task implements **microphone capture only**. It performs no speech
> recognition, produces no transcript, touches no Room / repositories, and
> adds no Vosk, Gemma, or summarization logic. It lays the PCM plumbing that a
> future Vosk recognizer (Task 3.2+) will consume.

## Scope

| In scope (this task)                              | Explicitly out of scope |
| ------------------------------------------------- | ----------------------- |
| Start / stop / pause / resume the microphone      | Vosk / speech recognition |
| Expose the raw PCM stream                         | Transcripts / text output |
| Audio focus + microphone permission handling      | Room / repositories / persistence |
| Run capture off the main thread                   | Memory creation / summarization |
| Release microphone resources correctly            | UI beyond state + duration |

## Audio pipeline

```
AudioRecorder (feature/conversation/audio/AudioRecorderImpl)
  │  android.media.AudioRecord   (source MIC, blocking reads on Dispatchers.IO)
  ▼
[ 16 kHz | mono | PCM 16-bit ]
  │  read() → ShortArray(CHUNK_SIZE_FRAMES = 4,096)  ≈ 256 ms per read
  ▼
PCMChunk(timestamp, sampleRate, samples: ShortArray)
  │  emitted on audioStream: Flow<PCMChunk>   (SharedFlow, DROP_OLDEST)
  ▼
VoskSpeechRecognitionEngine (core/speech, Task 3.2) — consumes the stream
```

- The read loop runs on `Dispatchers.IO`; the main thread is never blocked.
- The buffer is allocated **once** per session and reused; only the read slice
  is copied into each `PCMChunk`.
- The chunk stream is a `MutableSharedFlow` with a single-slot buffer and
  `DROP_OLDEST`, so a slow consumer never stalls the microphone.

## PCM format

`AudioConfiguration` locks the capture contract:

| Parameter    | Value                |
| ------------ | -------------------- |
| Sample rate  | `16_000` Hz          |
| Channels     | `1` (mono)           |
| Encoding     | `ENCODING_PCM_16BIT` (signed 16-bit little-endian) |
| Chunk size   | `4,096` frames (256 ms) |

Vosk models are trained on 16 kHz mono 16-bit PCM, so the chunks are already
in the recognizer's native format — no resampling or re-encoding will be needed
at integration time.

`PCMChunk` is deliberately **not** a `data class` (its `ShortArray` payload has
no content-based equality); it exposes `frameCount` and `durationMillis` helpers.

## Components

| Component | Responsibility |
| --------- | -------------- |
| `AudioRecorder` (interface) — `feature/conversation/audio` | `start()` / `pause()` / `resume()` / `stop()`; exposes `audioStream: Flow<PCMChunk>` and `status: StateFlow<RecorderStatus>`. |
| `AudioRecorderImpl` | `AudioRecord`-backed, `@Singleton`; runs the blocking read loop on `Dispatchers.IO`; typed failures. |
| `RecorderStatus` | `IDLE` / `RECORDING` / `PAUSED` — the recorder's own operational state. |
| `AudioConfiguration` — `core/audio` | 16 kHz / mono / PCM-16 constants + chunk size. |
| `PCMChunk` — `core/audio` | `timestamp`, `sampleRate`, `samples: ShortArray`. |
| `AudioCaptureState` | `PermissionRequired` / `Ready` / `Recording` / `Paused` / `Stopped` — the UI state. |
| `AudioCaptureException` | Typed: `PERMISSION_NOT_GRANTED`, `AUDIO_FOCUS_DENIED`, `INITIALIZATION_FAILURE`, `INVALID_STATE`, `READ_FAILURE`. |
| `AudioCaptureViewModel` | Maps permission + `RecorderStatus` → `AudioCaptureState`; monotonic elapsed-time ticker. |
| `AudioCaptureScreen` | Five states; shows recording duration only (no waveform, no transcript). |

The state split is deliberate: **the recorder owns its operational status** and
**the ViewModel owns the user-facing state**. Because the ViewModel derives its
state from `RecorderStatus`, transitions caused by audio-focus loss or a
mid-stream failure (recorder collapses to `IDLE`) are reflected in the UI
without the ViewModel having to guess.

## Resource lifecycle

- **Permission** — the screen requests `RECORD_AUDIO` via
  `rememberLauncherForActivityResult(RequestPermission())`; the ViewModel
  rechecks with `ContextCompat.checkSelfPermission` before every start.
- **Audio focus** — `start()` acquires `AUDIOFOCUS_GAIN_TRANSIENT`
  (`AudioFocusRequest`, API 26+). On `AUDIOFOCUS_LOSS` the recorder stops and
  releases the mic; on transient loss it pauses; on gain while paused it resumes.
- **Microphone** — `AudioRecord.Builder` with a buffer of
  `max(getMinBufferSize, chunkBytes)`. Every exit path (explicit `stop()`,
  read failure, focus loss) calls `releaseRecord()` (`stop()` + `release()`)
  and `abandonAudioFocusRequest()`.
- **Idempotent stop** — `stop()` is a no-op when already `IDLE`, so
  `ViewModel.onCleared()` and the focus-loss path can call it unconditionally.
- **Backpressure** — no chunk is ever queued unboundedly (single-slot
  `SharedFlow`), so a long recording cannot grow memory.

## Error handling

- `start()` throws `AudioCaptureException` for missing permission, denied focus,
  or a failed `AudioRecord`; the ViewModel surfaces the message via snackbar.
- `pause()` / `resume()` throw `INVALID_STATE` when called in the wrong state.
- A negative `AudioRecord.read()` result terminates the session and collapses
  the recorder to `IDLE` (the UI returns to `Stopped`) rather than crashing.

## Vosk integration (Task 3.2 / 3.3, separate)

```
AudioRecorder.audioStream: Flow<PCMChunk>
  ▼  ConversationSession (core wiring, Task 3.3)
  ▼  VoskSpeechRecognitionEngine.recognize(audioStream)   (core/speech, Task 3.2)
Flow<SpeechTranscript>   → future: transcript → summary (Gemma) → keyword extraction → MemoryEntity
```

The contract shape — a `Flow<PCMChunk>` at 16 kHz mono PCM-16 — was chosen so
the recognizer subscribes to the stream and calls `AcceptWaveForm` per chunk.
No change to `AudioRecorder`'s contract was needed: the Task 3.3
`ConversationSessionImpl` subscribes `engine.recognize(recorder.audioStream)`
and pauses/resumes by pausing the recorder itself. The shared audio value
types live in `core/audio` so both the recorder (`feature/conversation/audio`)
and the recognizer (`core/speech`) depend on a core package. See
`docs/conversation_session.md`.

## Verification

- `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` — green.
- No Vosk usage, no transcripts, no Room, no repositories, no dependency changes
  (only the `RECORD_AUDIO` manifest permission was added).
- No `TODO` / `FIXME` markers introduced.
