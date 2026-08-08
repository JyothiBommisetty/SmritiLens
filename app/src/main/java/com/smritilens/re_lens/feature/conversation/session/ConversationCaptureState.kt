package com.smritilens.re_lens.feature.conversation.session

/**
 * User-facing states of the conversation capture screen.
 */
sealed interface ConversationCaptureState {

    /** The microphone permission has not been granted. */
    data object PermissionRequired : ConversationCaptureState

    /** Permission granted; no session active, ready to start. */
    data object Ready : ConversationCaptureState

    /** Audio is being captured and recognized. */
    data object Recording : ConversationCaptureState

    /** Capture is suspended; the session can be resumed or stopped. */
    data object Paused : ConversationCaptureState

    /** A completed session; the microphone has been released. */
    data object Stopped : ConversationCaptureState
}
