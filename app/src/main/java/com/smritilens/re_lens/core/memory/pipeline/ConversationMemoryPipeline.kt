package com.smritilens.re_lens.core.memory.pipeline

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata

/**
 * Orchestrates one completed [ConversationArtifact] into a persisted memory.
 *
 * Pure orchestration over the existing Milestone 4 contracts — it reimplements
 * none of them and touches no DAO, Room, schema, Firebase or UI:
 *
 * 1. **Summarization** (Task 4.1): `SummarizationEngine` → [com.smritilens.re_lens.core.memory.ConversationSummary]
 * 2. **Keyword extraction** (Task 4.2): `KeywordExtractionEngine` → [com.smritilens.re_lens.core.memory.KeywordExtractionResult]
 * 3. **Memory build** (Task 4.3): `MemoryBuilder` → `MemoryDraft`
 * 4. **Persistence** (Task 4.4): `MemoryMapper` → `MemoryRepository.insert` → `memories`
 *
 * The pipeline owns no [kotlinx.coroutines.CoroutineScope] and no dispatcher —
 * it is a plain `suspend` orchestration, so the caller owns the coroutine and
 * its lifecycle. Each engine already manages its own threading where required
 * (the summarization engine runs inference off the main thread; the repository
 * delegates to Room's own executors), so no extra dispatcher hop is added.
 *
 * ## Metadata
 *
 * The caller-provided [MemoryBuildMetadata] (person id, location, importance,
 * source, positive flag) is passed to the builder unchanged. The artifact does
 * not carry any of those fields, so nothing is derived from it. An unresolved
 * person (`personId = null`) is handled by the builder exactly as before: it
 * derives `isPendingReview`. Conversation provenance (id, start/end, duration,
 * language) is preserved on [ConversationMemoryPipelineResult] for traceability
 * but is **not** persisted: `MemoryEntity` has no columns for it.
 *
 * ## Failures and cancellation
 *
 * Any failed stage throws a typed [ConversationMemoryPipelineException] whose
 * [ConversationMemoryPipelineException.Stage] identifies where the pipeline
 * stopped, carrying the original failure as `cause`. Persistence success is
 * reported only through the success result, never after a failed stage.
 * Genuine coroutine cancellation is **not** converted into a pipeline
 * exception — it propagates unchanged.
 *
 * ## Idempotency
 *
 * `MemoryEntity` has no conversation-derived dedup key (only the generated
 * `memoryId`), so executing [process] twice with the same artifact creates two
 * memories. No deduplication is performed here and none is designed into the
 * database; this is documented as future hardening.
 */
interface ConversationMemoryPipeline {

    /**
     * Processes [artifact] and returns the persisted memory plus conversation
     * provenance.
     *
     * @param artifact the completed conversation to persist; its `fullTranscript`
     *   drives summarization
     * @param metadata build context (person id, location, importance, source,
     *   positive flag) forwarded to the builder unchanged; defaults to a neutral
     *   [MemoryBuildMetadata]
     * @return the persisted memory and provenance on success
     * @throws ConversationMemoryPipelineException identifying the failing stage
     *   when any stage fails. Coroutine cancellation propagates unchanged.
     */
    suspend fun process(
        artifact: ConversationArtifact,
        metadata: MemoryBuildMetadata = MemoryBuildMetadata()
    ): ConversationMemoryPipelineResult
}