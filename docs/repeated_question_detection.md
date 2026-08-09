# Repeated Question Detection

Deterministic, on-device detection of whether a newly submitted question is the
same as or sufficiently similar to a recent question — **without** an LLM, cloud
API, embeddings, or vector search.

**Source:** `core/memory/question/` (production) + pure-JVM tests.

| File | Responsibility |
| ---- | -------------- |
| `RepeatedQuestionDetector` | Interface: `suspend fun detect(queryText, currentTime, repeatWindowMillis, similarityThreshold): RepeatedQuestionResult`. Read-only; never writes to storage. |
| `RepeatedQuestionDetectorImpl` | Default implementation. Queries exclusively through `QuestionLogRepository.observeAll()` (never the DAO), compares with token Jaccard. |
| `QuestionNormalization` | Deterministic text pipeline (lowercase ROOT → contraction expansion → punctuation/whitespace cleanup → tokenize → stop-word removal). |
| `RepeatedQuestionResult` | `isRepeated`, `normalizedQuery`, `matchedQuestionId?`, `matchedQuery?`, `similarityScore`, `repeatCount`, `windowMillis`. |
| `RepeatedQuestionException` | Typed failure: `EmptyQuery` / `InvalidWindow` / `InvalidThreshold`. |

Bound in the existing `di/MemoryModule` (no new module, no repository, no DAO).

## Normalization

`QuestionNormalization` is a pure, deterministic pipeline for both the incoming
query and every stored `queryText` (so any two phrasings carrying the same
meaningful words normalize identically):

1. **`lowercase(Locale.ROOT)`** — case-insensitive (never a locale-dependent
   lowercase).
2. **Contraction expansion** — a small fixed table (`won't`→`will not`,
   `don't`→`do not`, `can't`→`cannot`, `it's`→`it is`, …) applied
   with word boundaries so `can't` normalizes like `cannot`.
3. **Punctuation stripped** — every run of non `a-z0-9` becomes a space.
4. **Whitespace collapsed** — runs of whitespace become one space; trimmed.
5. **Tokenize on whitespace.**
6. **Stop words removed** — configured `DEFAULT_STOP_WORDS` (function words
   like `is`, `are`, `where`, `my`, `the`, `a`); **preserved meaningful words.**

This makes `"Where are my keys?"` and `"where, are my… keys"` both normalize to
`keys`.

## Similarity

Token-set **Jaccard similarity**:

```
J(A, B) = |A ∩ B| / |A ∪ B|
```

Emptys sets safely → `0.0`, never `NaN`/`Infinity`. Duplicates within one
normalized question are collapsed (each normalized set is unique); word order
carries no weight.

## Time window

Only question logs with `timestamp >= currentTime - repeatWindowMillis` are
eligible (`!timestamp.isBefore(cutoff)`). The window is **inclusive** at the
cutoff: a question logged exactly at `currentTime - repeatWindowMillis` is
inside the window. Logs timestamped *after* `currentTime` (clock skew) are also
eligible because they are "not older than the window" — deterministic and
documented.

Default: **10 minutes** (`DEFAULT_REPEAT_WINDOW_MILLIS = 10 * 60 * 1000`).

## Threshold

`repeated = bestSimilarity >= similarityThreshold`.

Default: **`0.5`** (`DEFAULT_SIMILARITY_THRESHOLD`).

Why 0.5:
- Near-identical phrasings (case/punctuation/whitespace/stop-word differences)
  normalize to **identical** token sets → Jaccard **1.0**, always detected.
- The threshold is inclusive, so an exact ½-overlap motif token pair is also a
  repeat.
- Overlapping single shared token (e.g. "keys" in two other words) yields
  `1/2 = 0.5` → detected. A question sharing *only* incidental content (e.g. an
  unrelated "keys") but differing everywhere else drops below 0.5 — not a
  repeat.

The value is **configurable per call**; callers may raise it for stricter
matching (fewer false positives) or lower it for a more generous repeat.

## Repeat-count behavior

`RepeatCount` is read from the matched `QuestionLogEntity.repeatCount`
(persisted, existing semantics — the engine does **not** create a second
counter). When no question repeats, `repeatCount` is `0`. **The engine never
increments or writes it.** A future consumer records/increments the existing
log via `QuestionLogRepository` (`insert` for a new question, `update` to bump
`repeatCount`/`lastAskedAt` on a match), preserving the single repeat-count
field owned by the persistence layer.

## Tie-breaking

Among all eligible logs the engine selects the highest **similarityScore**
first; on exact equal similarity, **newest `timestamp`** first; on an exact tie
of both, **ascending `questionId`**. Produces a strict total order → fully
deterministic.

## Repository interaction & limitations

- The engine queries **only** `QuestionLogRepository.observeAll()` and never
  `QuestionLogDao` or Room directly.
- Repository contract offers no time-windowed query, so the engine loads all
  logs then filters in memory — O(n) over the log table. Document as a
  scalability limitation; acceptable at domestic scale (a caregiver's daily
  questions), and intentionally chooses repository purity over a DAO bypass.
- The engine is **read-only**: recording the new question (and updating the
  repeat counter) is left to the future caller via the existing repository
  contract, keeping a single writer of `repeatCount`.
- `currentTime` is passed as a parameter (a deterministic clock seam) — no wall
  clock inside the engine, fully testable.

## Future semantic similarity improvements

- Synonym/lemma normalization (e.g. `keys`↔`key`, `glasses`↔`eyeglasses`) to
  lift identical-meaning variants toward Jaccard 1.0.
- IDF (inverse document frequency) weighting of tokens so rare content tokens
  outweigh function words.
- Fuzzy token matching (edit distance) for transcription typos/STT errors.
- Semantic (embedding-based) similarity later — explicitly out of scope here to
  keep the detector lightweight, deterministic, and offline-first.