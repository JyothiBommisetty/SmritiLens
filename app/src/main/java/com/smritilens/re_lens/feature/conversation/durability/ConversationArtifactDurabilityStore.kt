package com.smritilens.re_lens.feature.conversation.durability

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata

/**
 * Durable staging for completed [ConversationArtifact]s.
 *
 * The staging layer is the durability boundary for Task 5.8: an artifact is
 * written here **before** any pipeline processing begins, so a destroyed
 * ViewModel, a cancelled coroutine or a process death can never discard a
 * finalized conversation. Processing is at-least-once:
 *
 *  - [stage] persists the artifact + build metadata to durable storage;
 *  - [pending] returns every previously staged artifact (e.g. after a process
 *    restart) that has not yet been successfully persisted;
 *  - [complete] deletes the staged copy, and is called **only** after the
 *    memory pipeline has persisted the artifact successfully.
 *
 * Exactly-once delivery is intentionally **not** claimed: if the process dies
 * between a successful `MemoryRepository.insert` and [complete], the artifact
 * is replayed and creates a duplicate memory (the `memories` table has no
 * conversation-derived dedup key — see `ConversationMemoryPipeline` docs).
 */
interface ConversationArtifactDurabilityStore {

    /**
     * Durably stages [artifact] together with the caller's build [metadata].
     *
     * @return `true` when the artifact was durably accepted for processing;
     *   `false` when staging could not be completed (I/O failure) or
     *   [ConversationArtifact.conversationId] is not a safe file identity.
     */
    fun stage(artifact: ConversationArtifact, metadata: MemoryBuildMetadata): Boolean

    /**
     * Returns every staged artifact that has not yet been successfully
     * persisted. Malformed or unreadable staging entries are skipped, never
     * raised. Order is unspecified.
     */
    fun pending(): List<StagedConversationArtifact>

    /**
     * Removes the staged copy of the artifact identified by [conversationId].
     * Best effort: a failed delete leaves the copy in place for a later replay
     * and never fails the caller.
     */
    fun complete(conversationId: String)
}

/** A staged artifact and the build metadata that must be replayed with it. */
data class StagedConversationArtifact(
    val artifact: ConversationArtifact,
    val metadata: MemoryBuildMetadata
)
