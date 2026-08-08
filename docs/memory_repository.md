# Memory Repository (Task 4.4) — Persistence Boundary

## Responsibility

Task 4.4 completes the persistence leg of the memory pipeline. The output of
the Task 4.3 `MemoryBuilder` (an immutable `MemoryDraft`) is converted to a
Room `MemoryEntity` and written to the `memories` table through the existing,
authoritative `MemoryRepository` contract.

```
MemoryDraft
    ↓  data/mapper/MemoryMapper.toEntity()   (NEW, Task 4.4)
MemoryRepository                            (domain/repository, existing contract)
    ↓  MemoryRepositoryImpl                 (data/repository, existing impl)
MemoryEntity
    ↓
MemoryDao
    ↓
Room  (MemoryAssistantDatabase v2, `memories` table)
```

The reverse read path maps back with `MemoryMapper.toDraft()`:

```
Room -> MemoryDao -> MemoryRepositoryImpl.getById()/observeAll() -> MemoryEntity
    ↑  data/mapper/MemoryMapper.toDraft()
MemoryDraft
```

## What already existed vs what is new

The `MemoryRepository` interface (`domain/repository/MemoryRepository.kt`) and
`MemoryRepositoryImpl` (`data/repository/MemoryRepositoryImpl.kt`) already
implemented the full contract — `insert`, `update`, `delete`, `getById`,
`observeAll`, `observeByPersonId` — delegating to `MemoryDao` (suspend / Flow),
and were already bound in `di/DatabaseModule`. Task 4.4 **reused them
verbatim** and added the missing **mapping layer** that lets a domain
`MemoryDraft` cross the persistence boundary.

## The mapping boundary

`data/mapper/MemoryMapper.kt` is the **only** place that knows both the domain
draft and the Room entity:

| `MemoryDraft` field | `MemoryEntity` column | Preserved |
| ------------------- | --------------------- | --------- |
| `memoryId`          | `memoryId` (PK)       | ✅ |
| `personId`          | `personId` (FK → people, CASCADE) | ✅ |
| `title`             | — (no column)         | ➖ **not persisted** (see below) |
| `summary`           | `summary`             | ✅ |
| `keywords`          | `keywords`            | ✅ |
| `dateTime`          | `dateTime`            | ✅ |
| `location`          | `location`            | ✅ |
| `importanceScore`   | `importanceScore`     | ✅ |
| `sourceType`        | `sourceType`          | ✅ |
| `isPendingReview`   | `isPendingReview`     | ✅ |
| `isPositiveMemory`  | `isPositiveMemory`    | ✅ |

### `title` is not silently dropped

The authoritative `memories` schema (v2) has **no `title` column**, and the
schema is not changed by this task. `MemoryDraft.title` is derived metadata
(the builder takes it from the conversation summary), so it is:
- kept fully on the `MemoryDraft` (the pipeline never loses it while the draft
  exists), and
- documented, not dropped on the way into storage — `MemoryMapper.toDraft()`
  reconstructs `title` from `summary` on reads and its KDoc marks it
  best-effort.

If a dedicated title column is wanted later it requires a v3 schema migration
(expressly out of scope here).

### `importanceScore` nullability

`MemoryEntity.importanceScore` is nullable, while `MemoryDraft.importanceScore`
is non-null (the builder defaults it to `MemoryBuilderImpl.DEFAULT_IMPORTANCE_SCORE`).
`toEntity()` forwards the non-null value; `toDraft()` falls back to the same
builder default for hypothetical legacy rows that stored `NULL`.

## Error handling

**No new error/result architecture is introduced.** The project's existing
convention — followed by every `data/repository/*Impl` — is that repository
methods delegate directly to the DAO and let Room/SQLite failures propagate to
the caller. `MemoryRepositoryImpl` keeps that behaviour unchanged, and
`MemoryMapper` has no I/O so it cannot fail.

Concretely, persistence failures (e.g. a `personId` that violates the FK
`CASCADE` constraint to `people`) surface as the framework exception
(`android.database.sqlite.SQLiteConstraintException`) at the repository
boundary; the instrumented test
`insertWithUnknownPerson_persistenceFailurePropagates` pins this contract.
Mapping into `OperationResult` is deliberately **not** applied at the
repository layer because (a) it would require recreating the authoritative
`MemoryRepository` signatures and (b) no other repository in this codebase
wraps at this layer — `OperationResult` is the AI-engine boundary type.
Consumer ViewModels/use cases map errors to UI state, matching `RecognitionViewModel`
/ `CameraViewModel`.

## Threading

- All DAO access stays `suspend` / `Flow`-based; `MemoryRepositoryImpl` and the
  mapper perform **no** `runBlocking`, `Thread.sleep`, or main-thread
  blocking calls.
- Room executes queries on its own executors; the mapper is a stateless
  synchronous value-to-value function that runs inside the caller's coroutine.

## Keyword handling

- `MemoryDraft.keywords` / `MemoryEntity.keywords` are both `List<String>` and
  map field-for-field. No new serialization format is introduced.
- The existing `StringListConverter` (kotlinx JSON, registered on
  `MemoryAssistantDatabase`) stays the single converter for the column — the
  mapper never re-implements JSON.
- `LocalDateTime` continues to use the existing `LocalDateTimeConverter`
  (ISO_LOCAL_DATE_TIME); `SourceType` is stored by Room natively.

## Testing

`app/src/androidTest/java/com/smritilens/re_lens/data/repository/MemoryRepositoryInstrumentedTest.kt`
builds an **in-memory** Room database with the real schema and exercises the
full boundary:

1. Insert `MemoryDraft` (via `MemoryMapper` + repository)
2. Retrieve inserted memory
3. Update memory
4. Delete memory
5. Observe memory `Flow`
6. Person ID preserved (round-trip)
7. Keywords preserved
8. SourceType preserved
9. Pending-review flag preserved
10. Positive-memory flag preserved
11. Date/time preserved
12. Persistence failure handling (FK constraint)
13. Empty database

Plus a bonus `observeByPersonId` filter test. The tests never modify the
production schema.

Verified commands (see Task 4.4):
`assembleDebug`, `testDebugUnitTest`, `compileDebugAndroidTestKotlin`,
`lintDebug`.

## Future integration

- A future Task: wire a consumer that calls
  `MemoryBuilder.build(...)` → `MemoryMapper.toEntity(...)` →
  `MemoryRepository.insert(...)` so real conversations persist.
- The existing `MemoryRepository` contract type is the `MemoryEntity` itself
  (a `data/local` type exposed by the pre-existing interface). Moving to a
  full domain model at the interface would recreate that authoritative
  contract and is tracked as an intentional architectural deviation (see the
  final Task 4.4 report).