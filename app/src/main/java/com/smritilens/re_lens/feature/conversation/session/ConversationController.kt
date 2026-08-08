package com.smritilens.re_lens.feature.conversation.session

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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
 *  - [errorMessage] surfaces typed failures as a snackbar message.
 *
 * Command failures are swallowed into [errorMessage] so the ViewModel does not
 * need try/catch. Future summarization will hook into this controller (it
 * already collects every finalized transcript).
 */
@Singleton
class ConversationController @Inject constructor(
    private val session: ConversationSession
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val state: StateFlow<ConversationState> = session.state
    val elapsedMillis: StateFlow<Long> = session.elapsedMillis

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val assembler = TranscriptAssembler()

    init {
        scope.launch {
            session.events.collect { event ->
                when (event) {
                    is ConversationEvent.SessionStarted -> {
                        assembler.reset()
                        _liveTranscript.value = ""
                    }

                    is ConversationEvent.Error ->
                        _errorMessage.value = event.error.message
                            ?: "The conversation session failed."

                    else -> Unit
                }
            }
        }
        scope.launch {
            session.transcripts.collect { transcript ->
                _liveTranscript.value = assembler.onTranscript(transcript)
            }
        }
    }

    fun start() = runCatching { session.start() }
        .onFailure { onCommandFailure(it) }

    fun pause() = runCatching { session.pause() }
        .onFailure { onCommandFailure(it) }

    fun resume() = runCatching { session.resume() }
        .onFailure { onCommandFailure(it) }

    /** Ends the session; idempotent, never throws. Safe from [androidx.lifecycle.ViewModel.onCleared]. */
    fun stop() {
        session.stop()
    }

    /** Clears the last user-facing error message. */
    fun clearError() {
        _errorMessage.value = null
    }

    private fun onCommandFailure(e: Throwable) {
        _errorMessage.value = e.message ?: "The conversation session failed."
    }
}
