package com.smritilens.re_lens.feature.conversation.durability

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata
import kotlinx.coroutines.flow.StateFlow

/**
 * Application-lived coordinator for durable conversation-artifact processing.
 *
 * [ConversationController] submits every finalized artifact here and the
 * coordinator guarantees it is staged durably (via
 * [ConversationArtifactDurabilityStore]) **before** the app-lived
 * [ConversationArtifactProcessor] pushes it through the memory pipeline. The
 * UI never controls artifact lifetime: the coordinator survives ViewModel
 * destruction and process death, and replays anything still staged on startup.
 *
 * UI feedback flows only through [status] — a broadcast side channel that the
 * capture screen's ViewModel observes to render the existing
 * `"Saving memory..."` / `"Memory saved"` / stage-safe failure snackbars.
 */
interface ConversationArtifactDurabilityCoordinator {

    /** Broadcast side channel for processing status (never a control channel). */
    val status: StateFlow<ConversationMemoryStatus>

    /**
     * Begins the worker loop and replays anything left staged by a previous
     * process. Idempotent — safe to call from application startup and from a
     * screen's ViewModel.
     */
    fun start()

    /**
     * Durably stages [artifact] (+ [metadata]) and enqueues it for processing.
     *
     * @return [ConversationArtifactSubmissionResult.Accepted] when the artifact
     *   was durably accepted (even if it is only processed after a restart);
     *   [ConversationArtifactSubmissionResult.DuplicateRejected] when an
     *   artifact with the same [ConversationArtifact.conversationId] was
     *   already accepted in this process; [ConversationArtifactSubmissionResult.StageFailed]
     *   when the artifact could not be staged.
     */
    fun submit(
        artifact: ConversationArtifact,
        metadata: MemoryBuildMetadata = MemoryBuildMetadata()
    ): ConversationArtifactSubmissionResult
}

/** Outcome of submitting a finalized [ConversationArtifact] for durable processing. */
sealed interface ConversationArtifactSubmissionResult {

    /** The artifact was durably staged and will be processed (now or after restart). */
    data object Accepted : ConversationArtifactSubmissionResult

    /** Another submission with the same conversationId is already handled in this process. */
    data object DuplicateRejected : ConversationArtifactSubmissionResult

    /** The artifact could not be durably staged (I/O failure or unsafe id). */
    data object StageFailed : ConversationArtifactSubmissionResult
}

/** Broadcast processing status for one artifact at a time (single worker). */
sealed interface ConversationMemoryStatus {

    /** No artifact is being processed. */
    data object Idle : ConversationMemoryStatus

    /** An artifact is being processed; message strings are patient-safe. */
    data object Processing : ConversationMemoryStatus

    /** The artifact was persisted; [message] is the patient-safe success text. */
    data class Saved(val message: String) : ConversationMemoryStatus

    /** Retry was exhausted for the artifact; [message] is patient-safe. The staged copy is kept for a later replay. */
    data class Failed(val message: String) : ConversationMemoryStatus
}
