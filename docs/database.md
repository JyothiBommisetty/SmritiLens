# RElens — Local Database

> Milestone 0 — Task 0.2: Local Persistence Layer

Room-based local persistence for the SmritiLens wearable memory assistance
system. No business logic, AI, or application workflows are implemented here —
this milestone establishes the schema and data-access foundation only.

## Overview

| Property            | Value                                                        |
| ------------------- | ------------------------------------------------------------ |
| Database            | `MemoryAssistantDatabase` (`com.smritilens.re_lens.data.local`) |
| Version             | 1                                                            |
| Schema export       | Enabled — `app/schemas/com.smritilens.re_lens.data.local.database.MemoryAssistantDatabase/1.json` |
| Name                | `memory_assistant.db` (`Constants.DATABASE_NAME`)            |
| Dependencies        | `androidx.room` 2.8.4 (runtime, ktx, compiler via KSP 2.3.6) |
| Threading           | Suspend functions + `Flow` reactive queries                  |

> Room 2.8.4 is pinned because it is the version already proven compatible with
> this project's KSP2 / AGP 9.2.1 toolchain. IDs are stored as `TEXT` holding
> `UUID.toString()` — the standard Room practice for UUID primary keys.

## Entities

| Entity             | Table              | Purpose                                             |
| ------------------ | ------------------ | --------------------------------------------------- |
| `PersonEntity`     | `people`           | Known person profile for recognition & memory link  |
| `FaceEmbeddingEntity` | `face_embeddings` | One face embedding vector per person per angle     |
| `FaceCaptureEntity` | `face_captures`    | Persisted JPEG capture per person per angle (Task 2.3) |
| `MemoryEntity`     | `memories`         | A memory tied (optionally) to a person              |
| `ReminderEntity`   | `reminders`        | Caregiver/medicine reminder                          |
| `UnknownPersonEntity` | `unknown_people` | Detected-but-unidentified person awaiting review    |
| `QuestionLogEntity`| `question_logs`    | Conversation Q&A log, optionally linked to a memory |
| `PairConfigEntity` | `pair_configs`     | Wearable pairing configuration (patient ↔ caregiver) |

### Primary & Foreign Keys

| Entity            | Primary Key        | Foreign Key(s)                                        | On delete |
| ----------------- | ------------------ | ----------------------------------------------------- | --------- |
| people            | `personId`         | —                                                     | —         |
| face_embeddings   | `embeddingId`      | `personId` → people.personId                          | CASCADE   |
| face_captures     | `captureId`        | `personId` → people.personId                          | CASCADE   |
| memories          | `memoryId`         | `personId` → people.personId (nullable)               | CASCADE   |
| reminders         | `reminderId`       | —                                                     | —         |
| unknown_people    | `unknownPersonId`  | —                                                     | —         |
| question_logs     | `questionId`       | `matchedMemoryId` → memories.memoryId (nullable)      | SET_NULL  |
| pair_configs      | `pairToken`        | —                                                     | —         |

Foreign-key columns are indexed (`personId` on `face_embeddings`/`face_captures`/
`memories`, `matchedMemoryId` on `question_logs`) for join performance and to
satisfy Room's index lint rule.

## Relationships

- **people 1 ─ N face_embeddings** — a person owns multiple embeddings (one per
  capture angle). Deleting a person removes their embeddings (CASCADE).
- **people 1 ─ N face_captures** — a person owns the captured JPEG photos (one
  per angle, Task 2.3). Deleting a person removes their capture records
  (CASCADE; the files in `filesDir/face_captures` are managed by the app).
- **people 1 ─ N memories** — a memory belongs to at most one person; it is
  nullable so unlinked memories may exist. Deleting a person cascades.
- **memories 1 ─ 0..N question_logs** — a question log may reference the memory
  it matched. Deleting the memory sets `matchedMemoryId` to NULL so logs survive.

`reminders`, `unknown_people`, and `pair_configs` are standalone tables.

## Database Diagram (ASCII)

```
                     ┌────────────────────┐
                     │       people       │
                     │  PK personId (TEXT)│
                     └──────┬──────┬──────┘
                            │ 1    │ 1
                            │      │
              1..N          │      │ 0..N (nullable)
   ┌────────────────────┐   │      │
   │  face_embeddings   │   │      │
   │  PK embeddingId    │   │      │
   │  FK personId ──────┼───┘      │
   │  embedding (BLOB)  │          │
   │  captureAngle (TEXT)│         │
   └────────────────────┘          ▼
                        ┌────────────────────┐
                        │      memories      │
                        │  PK memoryId       │
                        │  FK personId (null)│
                        └─────────┬──────────┘
                                  │ 1 (nullable)
                                  │ SET_NULL
                        ┌─────────▼──────────┐
                        │   question_logs    │
                        │  PK questionId     │
                        │  FK matchedMemoryId│
                        └────────────────────┘

    Standalone:  reminders · unknown_people · pair_configs
```

## TypeConverters

Converters live in `data/local/converter` and are registered on the database
via `@TypeConverters`.

| Converter                | Maps                         | Stored as |
| ------------------------ | ---------------------------- | --------- |
| `LocalDateTimeConverter` | `LocalDateTime` ↔ ISO-8601 string | TEXT   |
| `FloatArrayConverter`    | `FloatArray` ↔ `ByteArray`   | BLOB      |
| `StringListConverter`    | `List<String>` ↔ JSON string | TEXT      |

Design notes:

- `FloatArray` is stored as a **BLOB** (big-endian, via `ByteBuffer`) — lossless
  and compact. It is never stored as a comma-separated string.
- `List<String>` uses JSON encoding (kotlinx-serialization, already a project
  dependency) so list elements may contain arbitrary characters losslessly.
- `LocalDateTime` uses ISO-8601 text for human-readable, timezone-safe storage.

## Enums

Enums are shared domain values in `core/model`, referenced by entities and
serialized to TEXT columns by Room's built-in enum support.

| Enum               | Values                                            | Used by          |
| ------------------ | ------------------------------------------------- | ---------------- |
| `ReminderStatus`   | `ACTIVE, COMPLETED, DISMISSED, CANCELLED`         | reminders        |
| `RepeatRule`       | `ONCE, DAILY, WEEKLY, MONTHLY`                    | reminders        |
| `PatientResponse`  | `NOT_ASKED, TAKEN, REFUSED, NO_RESPONSE`          | reminders        |
| `SourceType`       | `CAMERA, CONVERSATION, MANUAL, IMPORTED`          | memories         |
| `CaregiverStatus`  | `UNREVIEWED, APPROVED, REJECTED`                  | unknown_people   |
| `CaptureAngle`     | `FRONT, LEFT, RIGHT, UP, DOWN`                    | face_embeddings, face_captures |

## DAOs

Eight DAOs in `data/local/dao`, each exposing standard CRUD via suspend
functions plus `Flow`-based observation queries (simple, purpose-built queries
only — no complex SQL):

| DAO                 | Key observations                          |
| ------------------- | ----------------------------------------- |
| `PersonDao`         | all people (name asc), by id              |
| `FaceEmbeddingDao`  | by person (createdAt asc), delete by person |
| `FaceCaptureDao`    | by person (createdAt asc), delete by person |
| `MemoryDao`         | all (dateTime desc), by person            |
| `ReminderDao`       | all (reminderTime asc), by id             |
| `UnknownPersonDao`  | all (createdAt desc), by id               |
| `QuestionLogDao`    | all (timestamp desc), by id               |
| `PairConfigDao`     | latest (pairedAt desc, limit 1), by token |

## Repositories

- **Interfaces** — `domain/repository/*` (one per entity).
- **Implementations** — `data/repository/*Impl`, injected with their DAO; each
  method delegates directly to the DAO with **no business logic**.

> Pragmatic note: at this milestone the domain repository interfaces expose the
> data-layer entity types so implementations can simply delegate to their DAOs.
> A dedicated domain-model mapping layer can be introduced when use cases
> arrive in a later milestone.

## Dependency Injection

`di/DatabaseModule` (Hilt, `SingletonComponent`):

- `@Provides` the singleton `MemoryAssistantDatabase` (built with
  `Room.databaseBuilder`, migrates v1 → v2 via `MIGRATION_1_2` which creates
  `face_captures`).
- `@Provides` all eight DAOs from the database.
- `@Binds` each `*RepositoryImpl` to its domain interface (singleton).

## Verification

| Check                                    | Result |
| ---------------------------------------- | ------ |
| `./gradlew :app:assembleDebug`           | PASS   |
| `./gradlew :app:testDebugUnitTest`       | PASS   |
| `./gradlew :app:compileDebugAndroidTestKotlin` | PASS |
| `./gradlew :app:lintDebug`               | PASS   |
| Schema exported (`app/schemas/.../1.json`) | PASS   |
| No Room warnings, no TODOs, no unused code | PASS   |

> A runtime open/CRUD smoke test requires a device or emulator; none was
> available in this environment. Compile-time verification (including Hilt's
> graph validation) passed.
