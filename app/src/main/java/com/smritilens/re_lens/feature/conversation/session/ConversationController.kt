package com.smritilens.re_lens.feature.conversation.session

import com.smritilens.re_lens.core.conversation.ConversationArtifact
import com.smritilens.re_lens.core.conversation.ConversationBuilder
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * App-level coordinator for the conversation feature.
 *
 * The [ConversationSession] owns the mechanics (recorder + recognizer wiring,
 * state, timing); the controller owns the long-lived subscriptions that
 * translate the session into something a screen can render:
 *
 *  - [state] and [elapsedMillis] pass the session's state through unchanged;
 *  - [liveTranscript] assembles the finalized segments plus the current live
 *    hypothesis into a single readable string (display only — no
 *    summarization or keywords);
 *  - [artifacts] emits one immutable [ConversationArtifact] for every completed
 *    conversation (raw transcript + metadata only — no summarization);
 *  - [errorMessage] surfaces typed failures as a snackbar message.
 *
 * Command failures are swallowed into [errorMessage] so the ViewModel does not
 * need try/catch. Future summarization will consume [artifacts], hooking in
 * here without touching the session.
 */
@Singleton
class ConversationController @Inject constructor(
    private val session: ConversationSession
) {

    /** Test seam: dispatcher on which the controller's collectors run. */
    internal var flowContext: CoroutineContext = Dispatchers.Default

    private var scope: CoroutineScope? = null

    val state: StateFlow<ConversationState> = session.state
    val elapsedMillis: StateFlow<Long> = session.elapsedMillis

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _artifacts = MutableSharedFlow<ConversationArtifact>(
        replay = 0,
        extraBufferCapacity = 16,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /** Completed conversation artifacts, one per ended session. */
    val artifacts: Flow<ConversationArtifact> = _artifacts.asSharedFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val assembler = TranscriptAssembler()

    /** Active artifact builder, created per session and cleared on finish. */
    private var builder: ConversationBuilder? = null

    /**
     * Establishes the event/transcript subscriptions on first use (the session
     * only emits in response to a command, so a subscription is only needed
     * from the first [start] onwards). Lazy so tests can point [flowContext]
     * at a test dispatcher before collection starts.
     */
    private fun ensureSubscribed() {
        if (scope != null) return
        val created = CoroutineScope(SupervisorJob() + flowContext)
        scope = created
        created.launch {
            session.events.collect { event ->
                when (event) {
                    is ConversationEvent.SessionStarted -> {
                        assembler.reset()
                        _liveTranscript.value = ""
                        builder = ConversationBuilder()
                    }

                    is ConversationEvent.SessionStopped -> finalizeArtifact()

                    is ConversationEvent.Error -> {
                        _errorMessage.value = event.error.message
                            ?: "The conversation session failed."
                        finalizeArtifact()
                    }

                    else -> Unit
                }
            }
        }
        created.launch {
            session.transcripts.collect { transcript ->
                _liveTranscript.value = assembler.onTranscript(transcript)
                builder?.accept(transcript)
            }
        }
    }

    fun start() {
        ensureSubscribed()
        runCatching { session.start() }
            .onFailure { onCommandFailure(it) }
    }

    fun pause() {
        ensureSubscribed()
        runCatching { session.pause() }
            .onFailure { onCommandFailure(it) }
    }

    fun resume() {
        ensureSubscribed()
        runCatching { session.resume() }
            .onFailure { onCommandFailure(it) }
    }

    /** Ends the session; idempotent, never throws. Safe from [androidx.lifecycle.ViewModel.onCleared]. */
    fun stop() {
        ensureSubscribed()
        session.stop()
    }

    /** Clears the last user-facing error message. */
    fun clearError() {
        _errorMessage.value = null
    }

    /**
     * Finalizes the active builder into a completed [ConversationArtifact] and
     * emits it. Safe to call more than once: the builder is nulled here, so a
     * second invocation (e.g. an [ConversationEvent.Error] after a stop) is a
     * no-op.
     */
    private fun finalizeArtifact() {
        val current = builder ?: return
        builder = null
        runCatching { current.finish(session.elapsedMillis.value) }
            .onSuccess { _artifacts.tryEmit(it) }
            .onFailure {
                _errorMessage.value =
                    it.message ?: "The conversation could not be finalized."
            }
    }

    private fun onCommandFailure(e: Throwable) {
        _errorMessage.value = e.message ?: "The conversation session failed."
    }
}
