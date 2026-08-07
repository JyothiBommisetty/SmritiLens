# Recognition Engine (Task 2.6)

> Milestone 2 — Task 2.6 (Recognition Engine)
>
> This task implements the engine that **coordinates existing components** to
> recognize an aligned face. It implements no camera, no ML Kit, no face
> cropping, no embedding generation, and no cosine-similarity math of its own —
> it composes the Task 2.4 `FaceEmbeddingEngine`, the Task 2.5
> `EmbeddingComparator`, and the domain repositories.

## Scope

| In scope (this task)                     | Explicitly out of scope                              |
| ---------------------------------------- | ---------------------------------------------------- |
| Orchestrate embedding → compare → decide | Camera / ML Kit / FaceCropper / UI                   |
| Load the gallery through repositories    | Embedding generation (delegated to `FaceEmbeddingEngine`) |
| Rank top-5 candidates per person         | Cosine-similarity math (delegated to `EmbeddingComparator`) |
| Apply the threshold                      | Direct Room DAO access (repositories only)           |
| Return a typed result only               | Persisting unknown people / updating Room            |

## New components (`core/vision`)

| Component | Responsibility |
| --------- | -------------- |
| `RecognitionEngine` (interface) | `suspend recognize(AlignedFaceImage, threshold = 0.75f): RecognitionResult`. |
| `RecognitionEngineImpl` | Orchestrates the workflow; single-pass gallery scan with a fixed 5-slot candidate table; typed errors. `@Singleton` via `di/VisionModule`. |
| `model/RecognitionCandidate` | `personId`, `personName`, `similarityScore`. |
| `model/RecognitionResultKind` | `KNOWN`, `UNKNOWN`, `ERROR`. |
| `model/RecognitionResult` | `kind`, `bestMatch`, `candidates` (top 5), `inferenceTimeMillis`, `thresholdUsed`, typed `cause` on `ERROR`. |
| `RecognitionException` | Typed causes: `EMBEDDING_FAILED`, `UNUSABLE_QUERY`, `GALLERY_LOAD_FAILED`, `PEOPLE_LOAD_FAILED`. |

## Recognition workflow

```
AlignedFaceImage
  │ 1. FaceEmbeddingEngine.embed(alignedFace)        (Dispatchers.Default)
  ▼
FaceEmbedding (query)
  │ 2. FaceEmbeddingRepository.getAll()              (repositories only)
  ▼
[stored embeddings + personId]
  │ 3. EmbeddingComparator.compare(query, stored)    per row, single pass
  ▼
CandidateTable (fixed top-5, per-person best score)
  │ 4. PersonRepository.observePeople() → names
  ▼
top-5 ranked candidates
  │ 5. best.score >= threshold ?
  ├─ yes → KNOWN (bestMatch = candidates[0])
  └─ no  → UNKNOWN (bestMatch = null, candidates still returned)
```

- Step 1 failure → `ERROR(EMBEDDING_FAILED)`.
- Query embedding unusable (empty/non-finite/zero-magnitude) → `ERROR(UNUSABLE_QUERY)`.
- Gallery or people load failure → `ERROR(GALLERY_LOAD_FAILED)` / `ERROR(PEOPLE_LOAD_FAILED)`.
- Corrupt **stored** rows are skipped per-row (never fail the whole run).

`recognize` runs entirely on `Dispatchers.Default` and never blocks the main
thread. It never throws for expected failures — they are returned as
`ERROR` results with a typed `RecognitionException`.

## Candidate selection

- Every registered embedding is compared to the query (single pass).
- A person with several registered embeddings (e.g. the 5 registration
  angles) contributes only their **best** score, so each person appears at
  most once.
- The result exposes the **top 5 candidates, ranked descending** by
  similarity. `bestMatch` is the top of that list, and is non-null **only** for
  `KNOWN`.
- The ranked list is also returned for `UNKNOWN` — this is deliberate: it is
  the foundation for an "uncertain range" UX ("I think this might be Rahul")
  or a caregiver picking among likely matches, without any extra work.

## Threshold application

`matched` is `best.score >= threshold` (inclusive). The default threshold is
`EmbeddingComparator.DEFAULT_MATCH_THRESHOLD = 0.75f`, a conventional FaceNet
starting point. The threshold is a parameter of `recognize(...)` and echoed
back in `thresholdUsed`, so the "certain" vs "uncertain" bands are easy to
define on top of the ranked candidates without changing the engine.

| Band (example) | Behavior |
| -------------- | -------- |
| ≥ 0.94 | `KNOWN` — high-confidence match |
| 0.75–0.94 | `KNOWN` by default; the ranked candidates let a UI soften this ("I think this might be …") |
| < 0.75 | `UNKNOWN`, ranked candidates still available for caregiver choice |

## Performance

- **Single allocation-light pass** over the gallery: the query `FaceEmbedding`
  is reused for every comparison; only a tiny stored wrapper is allocated per
  row. The candidate table is a fixed 5-slot array updated in place (O(5)
  linear scan per row, no hashing).
- The result is a pure data object; no engine state is mutated between calls.
- `inferenceTimeMillis` measures the whole pipeline (embedding + scan).

## Future optimization

1. **Cached gallery:** cache `FaceEmbeddingRepository.getAll()` (plus a
   version/`updatedAt` check) so repeated recognition avoids the Room read.
2. **Precomputed norms:** the cosine-similarity doc already suggests caching
   each stored embedding's L2 norm at write time; `EmbeddingComparator` can
   later gain an array-based/batch API (`compareAll`) that turns every row into
   a dot product divided by cached norms, removing the per-row wrappers.
3. **Name cache:** a `personId → name` lookup cached alongside the gallery.
4. **Embedding from the aligned face is already off the main thread; a future
   pipeline may fuse embed + match into one suspend block for fewer scheduler
   hops.**

None of these change the public contract of this task.
