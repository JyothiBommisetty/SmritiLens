package com.smritilens.re_lens.feature.conversation.session

/**
 * Typed failure from the conversation session.
 *
 * This is the single error type the conversation feature surfaces to the UI.
 * It wraps the recorder pipeline failures ([Type.PERMISSION_NOT_GRANTED],
 * [Type.AUDIO_FOCUS_DENIED], [Type.INITIALIZATION_FAILURE], [Type.READ_FAILURE],
 * [Type.INVALID_STATE]) and the recognition pipeline failures
 * ([Type.RECOGNITION_UNAVAILABLE], [Type.RECOGNITION_FAILURE]) so a screen can
 * react to one hierarchy instead of two.
 *
 * @property type The failure category (see [Type]).
 */
class ConversationException(
    val type: Type,
    message: String? = null,
    cause: Throwable? = null
) : Exception(message, cause) {

    enum class Type {
        /** The operation is not valid for the current session state. */
        INVALID_STATE,

        /** The microphone permission is not granted. */
        PERMISSION_NOT_GRANTED,

        /** The device refused the audio-focus request. */
        AUDIO_FOCUS_DENIED,

        /** The microphone could not be opened or started. */
        INITIALIZATION_FAILURE,

        /** Reading PCM frames from the microphone failed at runtime. */
        READ_FAILURE,

        /** No Vosk model is present, or the model failed to initialize. */
        RECOGNITION_UNAVAILABLE,

        /** Streaming audio into the recognizer failed at runtime. */
        RECOGNITION_FAILURE
    }
}
