package com.smritilens.re_lens.feature.conversation.durability

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata
import com.smritilens.re_lens.feature.conversation.session.ConversationMemoryProcessor
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * App-lived worker behind [ConversationArtifactDurabilityCoordinator].
 *
 * ## Ownership and lifecycle
 *
 * The processor owns its own [CoroutineScope] (a [SupervisorJob] on
 * [Dispatchers.Default], created in [start]) — it is **not** bound to any
 * ViewModel, screen or activity. [start] is idempotent and is invoked at
 * application startup (startup replay) and defensively on every [submit], so
 * the worker is running whenever an artifact needs processing.
 *
 * ## Delivery model
 *
 * At-least-once: [submit] durably stages the artifact *before* returning
 * [ConversationArtifactSubmissionResult.Accepted], and the staged copy is
 * deleted ([ConversationArtifactDurabilityStore.complete]) **only** after the
 * pipeline reports success. A pipeline failure keeps the staged copy; retries
 * are bounded in-process ([MAX_ATTEMPTS] with a backoff of
 * `retryDelayMillis * attempt`); after exhaustion the artifact stays staged
 * and is replayed on the next application start. A crash between a successful
 * insert and the delete produces a duplicate memory on replay — exactly-once
 * is intentionally not claimed (see [ConversationArtifactDurabilityStore]).
 *
 * ## Deduplication
 *
 * [inFlight] guards each `conversationId` with an atomic
 * `ConcurrentHashMap`: a second submission of the same id is rejected for the
 * rest of the process. The id stays marked after processing so a duplicate
 * cannot slip through a retry path.
 *
 * ## Cancellation
 *
 * [CancellationException] from the pipeline is **never** swallowed or
 * converted into a failure status: it propagates out of the worker unchanged,
 * so the worker coroutine stops and the staged copy is kept for the next
 * restart. [delay] between retries is also cancellation-aware.
 *
 * ## Status side channel
 *
 * [status] is a broadcast-only [StateFlow] that drives the capture screen's
 * existing `"Saving memory..."` / `"Memory saved"` / stage-safe failure
 * snackbars. The UI reads it; it never controls artifact lifetime.
 */
internal class ConversationArtifactProcessor(
    private val store: ConversationArtifactDurabilityStore,
    private val memoryProcessor: ConversationMemoryProcessor,
    private val retryDelayMillis: Long = DEFAULT_RETRY_DELAY_MS
) : ConversationArtifactDurabilityCoordinator {

    /** Test seam: the context on which the processor's worker and replay run. */
    internal var coroutineContext: CoroutineContext = SupervisorJob() + Dispatchers.Default

    /**
     * Test seam: invoked synchronously on every [status] transition. Lets
     * pure-JVM tests observe the status side channel deterministically
     * (a concurrently-collected [StateFlow] conflates transitions when the
     * worker runs synchronously on an unconfined dispatcher).
     */
    internal var onStatus: (ConversationMemoryStatus) -> Unit = {}

    private val started = AtomicBoolean(false)
    private var scope: CoroutineScope? = null

    private val queue = Channel<StagedConversationArtifact>(Channel.UNLIMITED)
    private val inFlight = ConcurrentHashMap<String, Boolean>()

    private val _status =
        MutableStateFlow<ConversationMemoryStatus>(ConversationMemoryStatus.Idle)
    override val status: StateFlow<ConversationMemoryStatus> = _status.asStateFlow()

    private fun setStatus(status: ConversationMemoryStatus) {
        _status.value = status
        onStatus(status)
    }

    override fun start() {
        if (!started.compareAndSet(false, true)) return
        val created = CoroutineScope(coroutineContext)
        scope = created
        created.launch { worker() }
        created.launch { replayPending() }
    }

    override fun submit(
        artifact: ConversationArtifact,
        metadata: MemoryBuildMetadata
    ): ConversationArtifactSubmissionResult {
        start()
        if (inFlight.putIfAbsent(artifact.conversationId, true) != null) {
            return ConversationArtifactSubmissionResult.DuplicateRejected
        }
        if (!store.stage(artifact, metadata)) {
            inFlight.remove(artifact.conversationId)
            return ConversationArtifactSubmissionResult.StageFailed
        }
        queue.trySend(StagedConversationArtifact(artifact, metadata))
        return ConversationArtifactSubmissionResult.Accepted
    }

    private suspend fun worker() {
        for (staged in queue) {
            setStatus(ConversationMemoryStatus.Processing)
            try {
                processWithRetry(staged)
            } finally {
                setStatus(ConversationMemoryStatus.Idle)
            }
        }
    }

    private suspend fun replayPending() {
        for (staged in store.pending()) {
            if (inFlight.putIfAbsent(staged.artifact.conversationId, true) == null) {
                queue.trySend(staged)
            }
        }
    }

    private suspend fun processWithRetry(staged: StagedConversationArtifact) {
        var attempt = 1
        while (true) {
            val message = memoryProcessor.process(staged.artifact, staged.metadata)
            if (message == MEMORY_SAVED_MESSAGE) {
                store.complete(staged.artifact.conversationId)
                setStatus(ConversationMemoryStatus.Saved(message))
                return
            }
            if (attempt >= MAX_ATTEMPTS) {
                setStatus(ConversationMemoryStatus.Failed(message))
                return
            }
            attempt += 1
            if (retryDelayMillis > 0) {
                delay(retryDelayMillis * attempt)
            }
        }
    }

    private companion object {
        /**
         * Success text of [ConversationMemoryProcessor] (pinned by
         * `ConversationMemoryProcessorTest.success_returnsMemorySaved`); the
         * only signal that the pipeline persisted the memory, and therefore the
         * only signal that authorizes deleting the staged copy.
         */
        const val MEMORY_SAVED_MESSAGE = "Memory saved"

        const val MAX_ATTEMPTS = 3
        const val DEFAULT_RETRY_DELAY_MS = 500L
    }
}
