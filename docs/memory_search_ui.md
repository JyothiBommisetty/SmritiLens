# Memory Search UI (Task 5.2)

Patient-facing text search over the locally persisted memories, consumed
through the existing Task 4.5 `MemorySearchEngine`.

```
Home
  ↓  "Search Memory"
MemoryScreen
  ↓  text query
MemoryViewModel
  ↓  MemorySearchEngine.search(MemorySearchQuery(textQuery, limit = 50))
MemoryRepository (Room-backed)
  ↓
List<MemorySearchResult> (ranked)
  ↓  MemoryResultMapper
MemoryItem → MemoryCard
```

## Screen structure

`MemoryScreen` (`feature/memory`) renders inside the shared `AppScaffold`
(`title = "Memory"`, `onBack` from the existing `MemoryNavigation` route):

1. A single-line Material 3 `OutlinedTextField` bound to the ViewModel's query
   state (label and placeholder provided for an accessible hint; the IME
   search action also submits).
2. A `PrimaryButton` ("Search") using the existing shared component — no new
   button component. It is disabled while the query is blank.
3. State content driven by `MemoryUiState`.

No clear action, chips, date pickers, person filters, pagination, voice search
or highlighting in this first integration.

## ViewModel → engine flow

`MemoryViewModel` injects **only** the `MemorySearchEngine` interface. It never
touches `MemoryRepository`, `MemoryDao`, the Room database, or
`MemorySearchEngineImpl`, and never bypasses the engine.

- `query` (`StateFlow<String>`) tracks the field; `onQueryChange` updates it.
- `search()` trims the query; a blank query returns to `Idle` without calling
  the engine (no "empty query loads everything").
- Search runs **only** from an explicit user action (button or IME search key)
  — no per-keystroke search, no debounce, no Flow-based search.
- The engine is called with `MemorySearchQuery(textQuery = <normalized>, limit = 50)`.
  The fixed cap is not exposed in the UI.
- `viewModelScope.launch` drives the call; `CancellationException` is rethrown
  unchanged.

## Text-only scope

Only the `textQuery` dimension is used. The engine's other filters
(`personId`, `startDate`/`endDate`, `keywords`) are part of the contract but
are intentionally not exposed by this first UI. Voice search, semantic/fuzzy
search, and new database queries are out of scope.

## Result mapping

`MemoryResultMapper` (pure, no Android or database access beyond the
`MemoryEntity` already carried in each result) maps:

```
MemorySearchResult.memory (MemoryEntity) ──► MemoryItem ──► MemoryCard
```

- `title = memory.summary` (per the established `MemoryMapper.toDraft` /
  `HomeMemoryMapper` convention — `MemoryEntity` has no title column).
- `summary = memory.summary`
- `keywords = memory.keywords`
- `dateText` via the same convention as `HomeMemoryMapper.dateTextFor()`:
  `Today` → `Yesterday` → `MMMM d`.

The mapper takes the current `LocalDate` as an explicit input instead of
calling `LocalDate.now()` internally, keeping it deterministic and testable.

The engine's ranked order is preserved exactly; the mapper/screen never
re-rank results. `matchedKeywords`, `matchReason` and `relevanceScore` are
carried on each result but not rendered; the raw relevance score is never
shown to the patient.

## State model

`MemoryUiState` is a sealed interface:

| State     | Content                                        | Rendered as                              |
| --------- | ---------------------------------------------- | ---------------------------------------- |
| `Idle`    | no search performed                            | `EmptyState` ("Search your memories" / "Try a person, place, or keyword.") |
| `Loading` | search in flight                               | `LoadingIndicator("Searching…")`         |
| `Success` | `results: List<MemorySearchResult>`, `query`   | `LazyColumn` of `MemoryCard`s (weighted list area) |
| `Empty`   | `query` with no matches                        | `EmptyState` ("No memories found" / "Try a different search.") |
| `Error`   | safe user-facing `message`                     | `EmptyState(message)`                    |

## Error handling

- `MemorySearchException.InvalidDateRange` → "Please check your search dates."
- `MemorySearchException.InvalidLimit` → "Unable to search memories right now."
- Any other non-cancellation exception → "Unable to search memories right now."

Only safe, user-facing strings are shown — never exception messages, stack
traces, class names, or internal details. `CancellationException` is rethrown
unchanged. The current text-only UI should not normally trigger the typed
exceptions (dates are not exposed and `limit` is a fixed valid value), but they
are handled correctly regardless.

## Testing approach

JUnit-only pure JVM tests (no new dependencies). `MemoryResultMapperTest`
covers: summary → title, summary passthrough, keyword preservation, `Today`,
`Yesterday`, `MMMM d` for older dates, deterministic future-date formatting,
and input-order preservation across multiple results. All dates are fixed;
expected `MMMM d` strings are derived locale-aware (mirroring
`HomeMemoryMapperTest`), so the tests are deterministic under any default
locale.

The ViewModel is not unit-tested with Android/Robolectric (not available), and
the `MemorySearchEngine` already has its own 19 tests — they are not
duplicated here.

## Intentionally deferred

- Voice search / Vosk search
- Date pickers, person filters, keyword chips/filter controls
- Pagination, semantic/fuzzy search
- Match-reason / relevance display (e.g. `matchedKeywords` highlighting)
- Memory deletion, detail screen, editing
- New database queries

These belong to later tasks; `MemoryCard` and the design system are unchanged.
