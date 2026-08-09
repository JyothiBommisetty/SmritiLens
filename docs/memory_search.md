# Memory Search (Task 4.5)

## Responsibility

Task 4.5 implements a **deterministic** search engine over the already-persisted
memories, reading exclusively through the existing `MemoryRepository`. It is
the first real consumer of the Task 4.4 persistence boundary and produces
ranked `MemorySearchResult`s for a multi-dimensional `MemorySearchQuery`.

There is **no** vector database, embedding, FAISS, semantic similarity, LLM,
Voice search, or UI in this task.

## Search architecture

```
UI (future) ──► MemorySearchEngine (core/memory/search)
                        │
                        ▼ queries only
                  MemoryRepository        (domain/repository, authoritative)
                        │
                        ▼
                  MemoryDao ──► Room ("memories")
```

- `MemorySearchEngine` / `MemorySearchEngineImpl` live in
  `core/memory/search/`. The impl depends only on the `MemoryRepository`
  interface — it **never touches `MemoryDao` or Room directly** and **never
  modifies memories** (read-only).
- The pre-existing `core/ai/contracts/MemorySearchEngine` contract is
  untouched and remains contract-only; this new engine is the domain-driven
  implementation (same split pattern already used for summarization and
  keyword extraction).
- It is DI-bound in `di/MemoryModule` (`@Binds`, `@Singleton`).

## Query model

`MemorySearchQuery` (all filters optional, combined with **AND**):

| Field         | Type            | Semantics |
| ------------- | --------------- | --------- |
| `textQuery`   | `String?`       | free text; every whitespace-separated token must match at least one of: a stored **keyword** (exact or `≥3`-char partial), a **summary/location word** (exact or `≥3`-char prefix), or the **person id** (exact) |
| `personId`    | `String?`       | exact person; enforced **at the repository call** via `observeByPersonId` |
| `startDate`   | `LocalDate?`    | inclusive lower bound on the memory day |
| `endDate`     | `LocalDate?`    | inclusive upper bound on the memory day |
| `keywords`    | `List<String>`  | each term must appear **verbatim** (case-insensitive, normalized) among stored keyword terms — exact only, no substring |
| `limit`       | `Int?`          | cap on ranked results (`null` = unlimited); applied after ranking |

- **Empty query** → matches every memory (`UNRESTRICTED`, score `0`), newest
  first; an **empty database** → `emptyList()`. Both are safe, no errors.
- **Invalid input** → typed `MemorySearchException`:
  `InvalidDateRange` (start > end) and `InvalidLimit` (< 1).

## Case normalization

Every comparison runs through one normalizer:
`lowercase(Locale.ROOT)` → `trim` → collapse `\s+` to a single space.
Search terms and stored fields go through the same function, so casing and
accidental whitespace never affect a match. A stored keyword `Doctor` matches
the query `doctor`, and `hospital` matches the query text `" hOsp "`.

## Matching details

- **Stored keywords** are compared token-by-token:
  - exact: normalized stored keyword `==` query token;
  - partial: the shorter of the two has length `≥ 3` and is a substring of the
    longer (e.g. `doc` → `doctor`).
- **Summary / location words**: exact match, or the query token (length `≥ 3`)
  is a prefix of the word (e.g. `hosp` → `hospital`). Substrings shorter than
  3 characters never match, avoiding trivial false positives (`be` ⊄ `beach`).
- **Person association**: text can match the memory's `personId`; a dedicated
  `personId` filter matches exactly. Person *names* are not searchable — the
  `memories` table stores only `personId` and the schema is not changed
  (documented limitation).
- **Title**: `MemoryDraft.title` is not in the Room schema (see Task 4.4) so
  there is nothing to search; the limitation is documented, no schema change.
- Every token of `textQuery` must find a match somewhere (AND across tokens).

## Ranking

**Deterministic** — no randomness, no model. A memory's single *primary reason*
is the highest-priority tier it satisfies:

```
exact keyword match    KEY_MATCH             base 100
person match           PERSON_MATCH         base  80
summary text match     SUMMARY_MATCH        base  60
partial keyword match  PARTIAL_KEYWORD_MATCH base  40
date-only              DATE_MATCH           base  20
no filters             UNRESTRICTED         base   0
```

**Scoring formula** (`docs/memory_search.md` → `MemorySearchEngineImpl`):

```
relevanceScore = base(primaryReason)
              + 5 * exactMatchedKeywords      // stored keywords matched exactly (incl. keyword filter)
              + 3 * partialMatchedKeywords    // stored keywords matched partially
              + 1 * summaryTokenCount         // distinct query tokens matched in summary/location
```

**Total order** (guaranteed deterministic):
`relevanceScore` desc → `dateTime` desc → `memoryId` asc.

Example: keyword `doctor` (stored) + text `"doctor"` = `100 + 5 = 105`, which
sorts above a text-only summary match of `"doctor"` = `60 + 1 = 61`.

## Repository usage & the filtering limitation

The current authoritative `MemoryRepository` / `MemoryDao` expose **only**
`observeAll()` and `observeByPersonId(personId)` reads. There is **no
server-side text / keyword / date query** in the contract. This engine:

1. uses `observeByPersonId` whenever a `personId` filter is present (the one
   efficient, existing DB-level filter), and
2. otherwise reads `observeAll()` and applies text/keyword/date filtering **in
   memory**.

This is a **documented limitation**: with the existing repository API, a full
table read is required for any non-person query. Removing or extending the
DAOs would bypass the repository, which is explicitly disallowed — so
server-side pushdown is a later change to the *repository contract* (e.g. a new
DAO query), not something to retrofit here.

## Current limitations

- Text search is literal/rule based — no stemming, fuzzy, or synonym matching.
- No person-*name* search (schema stores only the person id; resolving names
  would require joining `people`, out of scope).
- `title` is not searchable — not persisted.
- No pagination beyond the `limit` cap; result `10`-level offsets are a future
  concern.
- Any single non-person filter loads the whole `memories` table (see above).

## Future semantic/vector search

The result shape (`MemoryEntity`, `relevanceScore`, `matchedKeywords`) is a
deliberate foundation swap-in later without changing the query contract:
embeddings, a vector index, or an LLM ranker would slot beneath/around this
engine behind the `MemorySearchEngine` interface, with the existing thresholds
tests guarding the deterministic contract quoted above.

## Testing

`app/src/test/.../core/memory/search/MemorySearchEngineTest.kt` — 19 pure-JVM
tests against a fake `MemoryRepository` covering the 16 required scenarios
(empty DB, empty query, text, case-insensitivity, keyword, person, start date,
end date, date range, combined, no-match, multiple matches, deterministic,
score ordering, duplicate keywords, invalid date range) plus partial-keyword,
person-association and `limit` coverage.