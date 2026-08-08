package com.smritilens.re_lens.core.conversation

/**
 * Language of a [ConversationArtifact]'s transcript.
 *
 * Speech recognition is currently English-only (Vosk `vosk-model-en-us`), so
 * [ENGLISH] is the only value today; the enum leaves room for future models
 * without changing the artifact shape.
 */
enum class ConversationLanguage {
    ENGLISH
}
