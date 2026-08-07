package com.smritilens.re_lens.core.vision.model

/**
 * Outcome of a recognition run.
 *
 * @property kind [RecognitionResultKind.KNOWN] when the best match met the
 *   threshold, [RecognitionResultKind.UNKNOWN] when nothing met it (including
 *   an empty or all-corrupt gallery), and [RecognitionResultKind.ERROR] when
 *   the pipeline could not produce a result.
 * @property bestMatch The matched person — non-null only for
 *   [RecognitionResultKind.KNOWN]; always the top of [candidates].
 * @property candidates The best candidates ranked by descending similarity
 *   (one per person, using each person's best embedding), up to
 *   `RecognitionEngine.TOP_CANDIDATE_COUNT` (5). Populated even for
 *   [RecognitionResultKind.UNKNOWN] so the UI can offer "this might be …"
 *   choices.
 * @property inferenceTimeMillis Wall-clock time of the whole recognition
 *   (embedding + gallery scan), in milliseconds.
 * @property thresholdUsed The threshold the decision was made with.
 * @property cause Present only for [RecognitionResultKind.ERROR]: the typed
 *   [com.smritilens.re_lens.core.vision.RecognitionException] describing the
 *   failure.
 */
data class RecognitionResult(
    val kind: RecognitionResultKind,
    val bestMatch: RecognitionCandidate?,
    val candidates: List<RecognitionCandidate>,
    val inferenceTimeMillis: Long,
    val thresholdUsed: Float,
    val cause: com.smritilens.re_lens.core.vision.RecognitionException? = null
)
