package com.smritilens.re_lens.feature.conversation.audio

/**
 * Typed failure from the audio capture pipeline.
 *
 * @property type The failure category (see [Type]).
 */
class AudioCaptureException(
    val type: Type,
    message: String? = null,
    cause: Throwable? = null
) : Exception(message, cause) {

    enum class Type {
        /** The microphone permission is not granted. */
        PERMISSION_NOT_GRANTED,

        /** The device refused the audio-focus request. */
        AUDIO_FOCUS_DENIED,

        /** The [android.media.AudioRecord] could not be created or started. */
        INITIALIZATION_FAILURE,

        /** The operation is not valid for the current recorder state. */
        INVALID_STATE,

        /** Reading PCM frames from the microphone failed at runtime. */
        READ_FAILURE
    }
}
