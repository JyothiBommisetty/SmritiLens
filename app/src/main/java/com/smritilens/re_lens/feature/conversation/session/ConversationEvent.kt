package com.smritilens.re_lens.feature.conversation.session

/**
 * One-shot lifecycle and failure notifications from a [ConversationSession].
 *
 * State transitions are already exposed through [ConversationSession.state];
 * this flow carries the *events* a UI/coordinator reacts to — most importantly
 * [Error], which does not alter [ConversationState] on its own beyond the
 * session collapsing to [ConversationState.STOPPED].
 */
sealed interface ConversationEvent {

    /** A new session began and the recorder started. */
    data object SessionStarted : ConversationEvent

    /** The active session was paused. */
    data object SessionPaused : ConversationEvent

    /** A paused session resumed. */
    data object SessionResumed : ConversationEvent

    /** The session ended and all resources were released. */
    data object SessionStopped : ConversationEvent

    /** A typed failure ended the session. */
    data class Error(val error: ConversationException) : ConversationEvent
}
