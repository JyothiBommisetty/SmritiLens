# Face Matching Strategy

## Current approach

Face recognition matches a query embedding against the enrolled gallery with a
single-pass **brute-force cosine scan** (`EmbeddingMatcher.bestMatch`). Every
stored row is compared; corrupt rows (wrong length, NaN/Inf, zero norm) are
skipped per-row instead of failing the pass. The highest score is compared to
the configured threshold, and a match at or above it resolves to a
`RecognizedPerson`.

## Why no approximate nearest neighbour (ANN) index

The matching workload is tiny:

- **Gallery size**: one embedding per person per enrolled angle. A caregiver's
  household is typically 2–10 people, each enrolled across 5 capture angles —
  so 10–50 rows in practice.
- **Dimensionality**: fixed 512-dim FaceNet embeddings.
- **Per-pass cost**: a 512-element fused multiply-add per row. For a 50-row
  gallery that is ~26k multiply-adds — on the order of **single-digit
  microseconds** on any modern phone CPU, and the pass is already off the main
  thread on `Dispatchers.Default`.

An ANN index (e.g. a product-quantized or HNSW library) would add a dependency,
build-time import of a native binary, and a tuning burden (nprobe, ef, index
build cadence) to optimize a search that is already effectively free at this
scale. It would also complicate the correctness story: approximate indexes can
miss the true nearest neighbour, which would silently change recognition
decisions for no measurable latency win.

## Determination

**Brute force remains the matching strategy for recognition.** Revisit ANN only
if the gallery grows past the thousands of rows (e.g. population-scale or
photo-library-scale matching), where a flat scan would become the bottleneck.
That is not a plausible path for a single-patient local-first app.
