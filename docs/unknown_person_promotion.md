# Unknown Person → People Promotion (Task 5.6)

Approved unknown people are promoted into the people gallery as a full
`PersonEntity` + `FaceEmbeddingEntity` + `FaceCaptureEntity` triple, and the
source `unknown_people` row is deleted only after all three writes succeed.

```
UnknownPeopleReviewScreen (Approved section)
  ↓  "Save as Person"
UnknownPeoplePromotionViewModel
  ↓  UnknownPersonPromoter.promote(unknownId)
   1. getById                        (UnknownPersonRepository)
   2. isEligible                     (must be APPROVED)
   3. getPersonByName(name)          (PersonRepository, case-insensitive)
        ↓ null?  [non-null → DuplicateName, silent no-op]
   4. personRepository.insert        (PersonEntity)
   5. faceEmbeddingRepository.insert (FaceEmbeddingEntity, embedding verbatim)
   6. faceCaptureRepository.insert   (FaceCaptureEntity)
   7. unknownPersonRepository.delete (only after all three inserts)
```

## Screen structure

The existing `UnknownPeopleReviewScreen` (Task 5.5) gains an **Approved**
section. UNREVIEWED rows keep their Approve/Reject flow unchanged. APPROVED rows
render the same card (with an "Approved" caption) and open a detail view whose
only action is **Save as Person** (`PrimaryButton`, disabled while a promotion
is in flight). No new navigation route, no schema change, no new UI component —
the screen reuses `AppScaffold`, `SectionHeader`, `UnknownPersonRow`,
`SnapshotPlaceholder`, `ReviewDetailsCard` and the established Snackbar pattern.

## Mapping rules (`UnknownPersonPromotionMapper`, pure/JVM)

| Target field              | Source / rule                                                             |
| ------------------------- | ------------------------------------------------------------------------- |
| `PersonEntity.name`       | `caregiverLabel` if non-blank, else `"Unknown Person"`                    |
| `PersonEntity.relationship` | `caregiverRelationship` if non-blank, else `"Unspecified"`              |
| `PersonEntity.notes`      | `null`                                                                    |
| `PersonEntity.snapshotPath` | copied verbatim (blank → `null`)                                        |
| `PersonEntity.highestConfidenceScore` | `confidenceScore` copied verbatim                            |
| `PersonEntity.isApprovedByCaregiver` | `true`                                                       |
| `PersonEntity.createdAt/updatedAt` | single `LocalDateTime.now()` passed into the mapper (deterministic) |
| `FaceEmbeddingEntity.embedding` | **reused verbatim** (same `FloatArray`, no copy)                  |
| `FaceEmbeddingEntity.captureAngle` | `FRONT` (synthesized — see below)                               |
| `FaceCaptureEntity.imagePath` | `snapshotPath` copied (blank → `""`)                             |
| IDs                          | caller-supplied UUIDs (`personId`, `embeddingId`, `captureId`)     |

Eligibility: only `CaregiverStatus.APPROVED` rows may be promoted;
`UNREVIEWED` / `REJECTED` are rejected with no writes and no delete.

### Synthesized capture angle (documented limitation)

`UnknownPersonEntity` carries no capture-angle data, so the promoted embedding
and capture are stored as `FRONT`. Recognition still works because
`FaceRecognitionEngineImpl` scans the full embedding gallery without filtering
by angle; the stated angle is an approximation and should be corrected by a
future re-capture.

## Duplicate protection

`PersonDao` gains a **query-only** addition (no schema / index / migration):

```sql
SELECT * FROM people WHERE name = :name COLLATE NOCASE LIMIT 1
```

exposed as `PersonRepository.getPersonByName(name)`. The check runs **before**
any write. On a match (exact or case-insensitive) the promotion is a silent
no-op: no target rows are inserted and the unknown row is **not** deleted.

## Ordering, atomicity and failure handling

- Insert order is `PersonEntity` → `FaceEmbeddingEntity` → `FaceCaptureEntity`,
  then the unknown-row delete last.
- The repository layer exposes **no transaction boundary** (all four
  repositories are single-statement DAO delegates), so the sequence is **not
  atomic**. If a later write fails, earlier rows remain and the exception
  propagates (the ViewModel maps it to "Unable to save this person."). On
  retry the duplicate guard stops before creating a second person and leaves
  the unknown row in place rather than deleting it.
- If the unknown-row delete fails, the three target rows remain and the
  exception propagates; the next attempt reports a duplicate name.
- `CancellationException` is rethrown unchanged.

## UI messaging

Only safe strings are shown, via the standard Snackbar
(`SnackbarHostState` + `LaunchedEffect` + `clearPromotionMessage`):

- Duplicate → "A person with this name already exists."
- Failure → "Unable to save this person."
- Success → the row disappears from the Approved list when the Room Flow
  re-emits (no success message needed).

## Testing approach

JUnit-only pure JVM tests (no new dependencies, no mocking framework):

- `UnknownPersonPromotionMapperTest` — eligibility, name/relationship fallbacks,
  all `PersonEntity` fields, verbatim embedding (same reference), FRONT angle,
  capture image-path fallback, deterministic mapping.
- `UnknownPersonPromoterTest` — recording fakes over the four repository
  interfaces: full promote (with write-order assertion), missing row, not
  approved, exact and case-insensitive duplicates (no writes, no delete),
  different existing name (no block), insert failure (partial writes remain,
  no delete), delete failure (rows persist, exception propagates).
- `UnknownPeopleReviewMapperTest` gains `approvedQueue` coverage (retention,
  exclusion, ordering/tie-break).

## Intentionally deferred

- Transactional promotion (no `@Transaction` boundary exists at the repository
  seam).
- Provenance link from the promoted person back to its unknown row.
- Angle correction UI / re-capture.
- Promotion from a list action (currently detail-only).
