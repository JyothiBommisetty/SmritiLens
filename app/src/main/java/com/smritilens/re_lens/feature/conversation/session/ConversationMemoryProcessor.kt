package com.smritilens.re_lens.feature.conversation.session

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.memory.builder.MemoryBuildMetadata
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipeline
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipelineException
import com.smritilens.re_lens.core.memory.pipeline.ConversationMemoryPipelineException.Stage
import kotlin.coroutines.cancellation.CancellationException

/**
 * Patient-facing adapter between the capture flow and the Task 4.7
 * [ConversationMemoryPipeline].
 *
 * This is pure orchestration over the existing pipeline: it forwards the
 * completed [ConversationArtifact] (with a caller-provided [MemoryBuildMetadata],
 * defaulting to a neutral one) and folds the outcome into a short,
 * patient-safe message. No summarization, keyword extraction, build or
 * persistence logic lives here, and no engine or repository is touched.
 *
 * ## Error handling
 *
 * A typed [ConversationMemoryPipelineException] is mapped by
 * [ConversationMemoryPipelineException.Stage] to a fixed, patient-safe string —
 * the original failure (and any message it carries) is never exposed. Any other
 * failure falls back to the same generic message. Genuine coroutine
 * cancellation is **not** swallowed: it is rethrown unchanged before any broad
 * catch, so the caller's coroutine (and its cancellation) behaves normally.
 *
 * ## Threading
 *
 * The processor owns no [kotlinx.coroutines.CoroutineScope] and no dispatcher —
 * it is a plain `suspend` function whose lifecycle belongs to the caller.
 */
internal class ConversationMemoryProcessor(
    private val pipeline: ConversationMemoryPipeline
) {

    /**
     * Processes [artifact] and returns a patient-safe message.
     *
     * @param artifact the completed conversation to persist
     * @param metadata build context forwarded to the pipeline unchanged;
     *   defaults to a neutral [MemoryBuildMetadata] (unresolved person →
     *   `personId = null` → `MemoryBuilder` derives `isPendingReview`)
     * @return "Memory saved" on success, or a fixed safe message on failure
     * @throws CancellationException unchanged when the pipeline is cancelled
     */
    suspend fun process(
        artifact: ConversationArtifact,
        metadata: MemoryBuildMetadata = MemoryBuildMetadata()
    ): String =
        try {
            pipeline.process(artifact, metadata)
            MESSAGE_SUCCESS
        } catch (e: CancellationException) {
            throw e
        } catch (e: ConversationMemoryPipelineException) {
            messageFor(e.stage)
        } catch (e: Exception) {
            MESSAGE_GENERIC_FAILURE
        }

    private fun messageFor(stage: Stage): String = when (stage) {
        Stage.SUMMARIZATION -> MESSAGE_SUMMARIZATION
        Stage.KEYWORD_EXTRACTION -> MESSAGE_KEYWORD_EXTRACTION
        Stage.MEMORY_BUILD -> MESSAGE_MEMORY_BUILD
        Stage.PERSISTENCE -> MESSAGE_PERSISTENCE
    }

    private companion object {
        const val MESSAGE_SUCCESS = "Memory saved"
        const val MESSAGE_SUMMARIZATION = "Memory summarization failed."
        const val MESSAGE_KEYWORD_EXTRACTION = "Memory keyword extraction failed."
        const val MESSAGE_MEMORY_BUILD = "Memory creation failed."
        const val MESSAGE_PERSISTENCE = "Memory could not be saved."
        const val MESSAGE_GENERIC_FAILURE = "Memory could not be saved."
    }
}
