package com.smritilens.re_lens.feature.conversation.session

/**
 * Operational state of a [ConversationSession].
 *
 * A session moves `IDLE → RECORDING ⇄ PAUSED → STOPPED`. [start] is valid from
 * `IDLE` (first session) and `STOPPED` (a new session); [STOPPED] is the
 * terminal state of a completed or failed session.
 */
enum class ConversationState {

    /** No active session; the microphone is released. */
    IDLE,

    /** Capturing PCM audio and streaming it into the recognizer. */
    RECORDING,

    /** Capture is suspended; the session can be resumed or stopped. */
    PAUSED,

    /** A completed (or failed) session; all resources are released. */
    STOPPED
}
