package com.smritilens.re_lens.data.mapper

import com.smritilens.re_lens.core.memory.builder.MemoryBuilderImpl
import com.smritilens.re_lens.core.memory.builder.MemoryDraft
import com.smritilens.re_lens.data.local.entity.MemoryEntity

/**
 * Boundary converter between the domain [MemoryDraft] (Task 4.3) and the Room
 * [MemoryEntity].
 *
 * This is the only place that knows both sides of the persistence boundary, so
 * a [MemoryDraft] can be written to the `memories` table and a stored entity
 * can be read back as a domain draft without exposing [MemoryEntity] upward.
 *
 * ## Field preservation
 *
 * [toEntity] copies every draft field that has a backing column onto the
 * entity: `memoryId`, `personId`, `summary`, `keywords`, `dateTime`,
 * `location`, `importanceScore`, `sourceType`, `isPendingReview` and
 * `isPositiveMemory`. Nothing that can be stored is dropped.
 *
 * [MemoryDraft.title] has **no Room column** in the authoritative `memories`
 * schema (the database is owned by `MemoryAssistantDatabase` v2 and is not
 * altered here), so it is intentionally not persisted. It is not silently
 * discarded either: the builder derives it from the summary, it remains fully
 * available on the draft, and [toDraft] reconstructs it from the stored
 * summary (see below) so a read path still yields a non-null title.
 *
 * ## Errors
 *
 * This mapper is a plain value-in → value-out function with no failure modes.
 * Persistence failures (for example a `personId` that violates the FK CASCADE
 * constraint to `people`) belong to the Room layer and propagate through the
 * repository unchanged, per the codebase's existing repository convention
 * (see `docs/memory_repository.md`).
 *
 * ## Threading
 *
 * The mapper is stateless and synchronous; callers drive it from the same
 * coroutine that performs the suspend/Flow DAO calls. No threading concern.
 */
object MemoryMapper {

    /** Maps a domain [MemoryDraft] onto a persisted [MemoryEntity]. */
    fun toEntity(draft: MemoryDraft): MemoryEntity =
        MemoryEntity(
            memoryId = draft.memoryId,
            personId = draft.personId,
            summary = draft.summary,
            keywords = draft.keywords,
            dateTime = draft.dateTime,
            location = draft.location,
            importanceScore = draft.importanceScore,
            sourceType = draft.sourceType,
            isPendingReview = draft.isPendingReview,
            isPositiveMemory = draft.isPositiveMemory
        )

    /**
     * Reconstructs a domain [MemoryDraft] from a persisted [MemoryEntity] with
     * every stored field preserved. The only field the entity cannot carry is
     * [MemoryDraft.title] (no column); it is re-derived from
     * [MemoryEntity.summary] and documented as best-effort.
     */
    fun toDraft(entity: MemoryEntity): MemoryDraft =
        MemoryDraft(
            memoryId = entity.memoryId,
            personId = entity.personId,
            title = entity.summary,
            summary = entity.summary,
            keywords = entity.keywords,
            dateTime = entity.dateTime,
            location = entity.location,
            importanceScore = entity.importanceScore
                ?: MemoryBuilderImpl.DEFAULT_IMPORTANCE_SCORE,
            sourceType = entity.sourceType,
            isPendingReview = entity.isPendingReview,
            isPositiveMemory = entity.isPositiveMemory
        )
}