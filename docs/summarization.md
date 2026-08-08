# Summarization Engine (Task 4.1)

> Milestone 4 — Task 4.1 (Summarization Engine)
>
> This task builds the production on-device summarization pipeline in
> `core/memory/`. It accepts the Task 3.4 `ConversationArtifact` and returns an
> immutable `ConversationSummary`. It does **not** implement keyword extraction,
> memory creation, Room, repositories, search, repeated-question detection, or
> persistence.

## Scope

| In scope (this task)                              | Explicitly out of scope |
| ------------------------------------------------- | ----------------------- |
| `core/memory/` summarization package              | Keyword extraction      |
| `SummarizationEngine` (accepts `ConversationArtifact`) | Memory creation     |
| `GemmaSummarizationEngine` + `SummaryModelLoader` | Room / repositories     |
| `ConversationSummary` (immutable result)          | Search / repeated questions |
| Typed `SummarizationResult` / `SummarizationException` | Persistence        |

## Architecture

```
ConversationArtifact  (Task 3.4 — the ONLY input)
        │  fullTranscript
        ▼
SummarizationEngine  (interface)
        │  GemmaSummarizationEngine
        │     │  buildPrompt(transcript) internally
        │     ▼
        │  LlmTextGenerator ──► MediaPipe LlmInference (Gemma .gguf)
        │     │  generateResponse(prompt)        [off main thread]
        │     ▼
        │  parseResponse (escaped-string-aware JSON)
        ▼
ConversationSummary  (immutable: title, summary, bulletPoints,
                       generatedAt, processingTimeMillis, modelVersion)
```

| Component | Responsibility |
| --------- | -------------- |
| `SummarizationEngine` | Contract: `suspend fun summarize(artifact: ConversationArtifact): SummarizationResult`. The artifact is the only input and is never modified. |
| `GemmaSummarizationEngine` | `@Singleton` MediaPipe Gemma implementation. Builds the prompt internally, runs blocking `generateResponse` on `Dispatchers.Default`, parses the JSON, stamps timing + `modelVersion`. No keyword extraction, no saving. |
| `SummaryModelSource` | Interface behind which the model lives, so the engine is pure-JVM testable. Exposes `modelVersion` and `llmOrNull()` / `requireLlm()`. |
| `SummaryModelLoader` | `@Singleton`, `@Inject(Context)`. Loads `LlmInference` **once** (synchronized, cached for the process lifetime) from `filesDir/gemma_model.gguf` or `assets/gemma_model.gguf`. Absent model → `null`; corrupt model → typed `MODEL_LOAD_FAILURE`. |
| `ConversationSummary` | Immutable result: `title`, `summary`, `bulletPoints`, `generatedAt`, `processingTimeMillis`, `modelVersion`. |
| `SummarizationResult` | Sealed outcome: `Success(summary)` / `Failure(error)`. Expected failures are values, not exceptions. |
| `SummarizationException` | Typed failures: `MODEL_NOT_AVAILABLE`, `MODEL_LOAD_FAILURE`, `INVALID_INPUT`, `INFERENCE_FAILURE`, `PARSE_FAILURE`. |

## Pipeline

1. **`ConversationArtifact`** — a Task 3.4 artifact (immutable) arrives. Only
   `fullTranscript` is used; the artifact is never mutated.
2. **Prompt generation** — the engine builds a JSON-instructed prompt internally
   (title / summary / bulletPoints) and appends the transcript.
3. **Gemma** — the engine obtains the reused `LlmInference` from the loader
   (created once) and calls `generateResponse(prompt)` off the main thread.
4. **`ConversationSummary`** — the response is parsed with an escaped-string-aware
   JSON extractor; the engine stamps `generatedAt` (clock seam), `processingTimeMillis`
   (measured around the inference) and `modelVersion` (from the loader).

Failure mapping: blank transcript → `INVALID_INPUT`; no model → `MODEL_NOT_AVAILABLE`;
corrupt model → `MODEL_LOAD_FAILURE`; unparseable/incomplete output → `PARSE_FAILURE`;
native failure → `INFERENCE_FAILURE`. Coroutine cancellation is never swallowed into a
`Failure` — it propagates (interrupted inference stays an interruption).

## Performance

- **Model reuse** — `SummaryModelLoader` creates the `LlmInference` instance once,
  under a lock, and caches it for the process lifetime.
- **Off the main thread** — the whole call runs on `Dispatchers.Default`.
- **Future streaming** — the native interaction is isolated behind the internal
  `LlmTextGenerator` seam; a future streaming path can swap the blocking
  `generateResponse` for `generateResponseAsync` without changing the engine's
  contract or the summary shape.

## Future keyword extraction (not in this task)

```
ConversationSummary ──► KeywordExtractionEngine.extractKeywords(summary)  (later)
                          └─ MemoryBuilder → MemoryEntity                 (later, Room)
```

The engine intentionally stops at `ConversationSummary`. Keyword extraction,
memory creation and persistence plug in downstream — never inside the engine.

## Verification

- `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug --console=plain` — green.
- 63 pure-JVM unit tests (11 new in `GemmaSummarizationEngineTest`: model
  unavailable, empty/blank conversation, normal conversation, timing, long
  conversation, model-load failure, unparseable output, missing fields,
  inference failure, interrupted inference).
- No keyword extraction, no memory creation, no Room, no repositories, no
  search, no repeated-question logic, no persistence, no `MemoryEntity`,
  no dependency changes (MediaPipe `tasks-genai` already present).
- No `TODO` / `FIXME` markers introduced.
