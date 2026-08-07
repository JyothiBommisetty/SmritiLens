package com.smritilens.re_lens.core.vision.model

/**
 * Classification of a [RecognitionResult].
 */
enum class RecognitionResultKind {
    /** The best candidate met the match threshold. */
    KNOWN,

    /** No candidate met the threshold (or the gallery was empty). */
    UNKNOWN,

    /** The pipeline failed and produced no scores. */
    ERROR
}
