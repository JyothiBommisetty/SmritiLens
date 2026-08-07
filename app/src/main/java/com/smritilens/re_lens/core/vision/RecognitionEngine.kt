package com.smritilens.re_lens.core.vision

import com.smritilens.re_lens.core.vision.model.AlignedFaceImage
import com.smritilens.re_lens.core.vision.model.RecognitionResult

/**
 * Recognizes an aligned face against the registered gallery.
 *
 * This engine **coordinates existing components** — it implements no camera,
 * no ML Kit, no face cropping, no embedding generation, and no cosine-similarity
 * math. It depends only on:
 * - [FaceEmbeddingEngine] (Task 2.4) to embed the aligned face;
 * - [EmbeddingComparator] (Task 2.5) to score candidates;
 * - `PersonRepository` and `FaceEmbeddingRepository` (domain layer) to load the
 *   gallery and person names. It never touches Room DAOs directly.
 *
 * It returns a [RecognitionResult] only: it does not persist unknown people,
 * does not update Room, and does not modify repositories. Persistence of
 * unknown people is a later milestone.
 */
interface RecognitionEngine {

    /**
     * Recognizes [alignedFace] against every registered embedding.
     *
     * The result always carries a ranked [RecognitionResult.candidates] list
     * (top 5 people, one per person using their best embedding) so callers can
     * offer "this might be …" choices even below the threshold.
     *
     * Never throws for expected failures: embedding, gallery-load, and
     * people-load failures are returned as
     * [com.smritilens.re_lens.core.vision.model.RecognitionResultKind.ERROR]
     * with a typed [RecognitionException].
     *
     * @param threshold Similarity at/above which the best candidate is
     *   [com.smritilens.re_lens.core.vision.model.RecognitionResultKind.KNOWN].
     */
    suspend fun recognize(
        alignedFace: AlignedFaceImage,
        threshold: Float = EmbeddingComparator.DEFAULT_MATCH_THRESHOLD
    ): RecognitionResult
}
