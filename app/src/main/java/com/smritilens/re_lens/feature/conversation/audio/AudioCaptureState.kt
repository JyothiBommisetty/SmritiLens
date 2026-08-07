package com.smritilens.re_lens.feature.conversation.audio

/**
 * User-facing states of the audio capture screen.
 */
sealed interface AudioCaptureState {

    /** The microphone permission has not been granted. */
    data object PermissionRequired : AudioCaptureState

    /** Permission granted; the recorder is idle and ready to record. */
    data object Ready : AudioCaptureState

    /** Audio is being captured. */
    data object Recording : AudioCaptureState

    /** Capture is suspended; the recording can be resumed or stopped. */
    data object Paused : AudioCaptureState

    /** A completed recording session; the microphone has been released. */
    data object Stopped : AudioCaptureState
}
