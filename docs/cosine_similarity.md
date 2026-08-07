# Cosine Similarity Engine (Task 2.5)

> Milestone 2 — Task 2.5 (Embedding Comparison)
>
> This task implements a production-grade comparator for two face embeddings
> (`FaceEmbedding`, Task 2.4 output). It is **only** responsible for comparing
> embeddings: no recognition, no identity lookup, no Room, no repositories, no
> persistence, no UI, no camera, no FaceNet inference, and no `Person` objects.

## Scope

| In scope (this task)                      | Explicitly out of scope               |
| ----------------------------------------- | ------------------------------------- |
| Compare exactly two `FaceEmbedding`s      | Recognition / identity classification |
| Validate vectors + threshold              | Database searches / repositories      |
| Compute cosine similarity + distance      | Persistence / UI / camera             |
| Decide `matched` from a threshold         | FaceNet / ML Kit inference            |
| Return an immutable comparison result     | Returning `Person` objects            |

## New components (`core/vision`)

| Component | Responsibility |
| --------- | -------------- |
| `EmbeddingComparator` (interface) | `compare(first, second, threshold = 0.75f): EmbeddingComparisonResult`. The pure matching boundary. |
| `CosineSimilarityComparator` | Single-pass cosine-similarity implementation with full validation. `@Singleton` via `di/VisionModule`. |
| `model/EmbeddingComparisonResult` | `similarityScore`, `distance`, `matched`, `thresholdUsed` (immutable). |
| `EmbeddingComparisonException` | Typed failures: `MISMATCHED_VECTOR_SIZE`, `EMPTY_VECTOR`, `NON_FINITE_VALUES`, `ZERO_MAGNITUDE`, `INVALID_THRESHOLD`. |

## Cosine similarity formula

For two vectors `a` and `b` of equal length `D`:

```
              a · b              Σᵢ aᵢ bᵢ
cos(θ) = ───────────── = ───────────────────────
          ‖a‖ · ‖b‖     √(Σᵢ aᵢ²) · √(Σᵢ bᵢ²)
```

- `similarityScore = cos(θ) ∈ [-1, 1]`: `1` = same direction, `0` =
  orthogonal, `-1` = opposite directions.
- `distance = 1 - similarityScore ∈ [0, 2]`: `0` = identical direction.
- `matched = similarityScore >= threshold`.

This is mathematically equivalent to normalizing both vectors and taking their
dot product, so the comparator "normalizes" via the formula without allocating
normalized copies of the caller-owned `FloatArray`s.

## Validation

Before any math, the comparator rejects invalid input with a typed
[`EmbeddingComparisonException`]:

| Check | Failure |
| ----- | ------- |
| Same vector size (`a.size == b.size`, consistent with `vectorSize`) | `MISMATCHED_VECTOR_SIZE` |
| Non-empty vectors | `EMPTY_VECTOR` |
| All values finite (no NaN/±Infinity) | `NON_FINITE_VALUES` |
| Non-zero magnitude (a zero vector makes `0/0`) | `ZERO_MAGNITUDE` |
| Threshold finite and within `[-1, 1]` | `INVALID_THRESHOLD` |

No failure path returns a fabricated score.

## Threshold philosophy

FaceNet produces normalized-ish 512-dim embeddings where the cosine similarity
between embeddings of the same person is typically high (often `> 0.7`) and
between different people clearly lower. A single scalar threshold trades two
error types:

- **False acceptance** (threshold too low) — a stranger is treated as the
  person.
- **False rejection** (threshold too high) — the person is treated as unknown.

The conventional FaceNet starting point is `0.75`
(`EmbeddingComparator.DEFAULT_MATCH_THRESHOLD`). The threshold is a **parameter
of `compare`, not a stored constant of the comparison**, so a later recognition
task can tune it per gallery without changing the comparator. `thresholdUsed`
is echoed back on every result so callers can log/audit which decision rule
produced `matched`.

## Floating-point considerations

- **Double accumulation:** the dot product and squared norms accumulate in
  `Double`; over 512 dimensions `Float` accumulation can drift, and the single
  division is the main source of error. The final score is narrowed to `Float`
  for the result and threshold comparison.
- **Non-finite inputs** are rejected before math (validation loop) rather than
  allowing NaN to propagate into the score.
- **Zero magnitude** is a genuine undefined `0/0` and is rejected rather than
  coerced.
- Results live in `[-1, 1]` mathematically; a tiny rounding drift outside that
  range is clipped only by the caller if a strict range matters (the
  comparator leaves the raw value, since `>= threshold` behaves correctly for
  threshold ≤ 1).

## Performance

- **Single pass:** one loop computes the dot product and both squared norms
  (three `Double` accumulators updated per element). No second pass for
  normalization, no temporary arrays.
- **Zero allocations:** only loop-local primitives; the sole allocation is the
  returned `EmbeddingComparisonResult`.
- The comparator is stateless (`@Singleton`) and thread-safe — one instance
  serves all callers.

## Future: batch optimization

A later recognition task will compare a query embedding against many stored
embeddings. Two straightforward upgrades preserve this comparator's contract:

1. **Precomputed norms:** the L2 norms of stored gallery embeddings can be
   computed once at write time and cached, turning each comparison into a
   single dot product divided by cached norms — replacing the per-comparison
   `√(Σᵢ aᵢ²)` work with one multiply.
2. **`compareAll(query, gallery)`:** a batch API on `EmbeddingComparator`
   (or a small driver over it) that loops comparisons internally, reusing a
   single result writer, so the O(D) cost is amortized over N gallery entries
   and allocations stay near zero.

Neither changes how a single pair is scored; both are pure performance layers
on top of this task.
