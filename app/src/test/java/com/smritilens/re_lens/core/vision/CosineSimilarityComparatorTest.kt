package com.smritilens.re_lens.core.vision

import com.smritilens.re_lens.core.vision.model.FaceEmbedding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CosineSimilarityComparatorTest {

    private val comparator = CosineSimilarityComparator()

    private fun embedding(vararg values: Float) = FaceEmbedding(
        embedding = values,
        vectorSize = values.size,
        inferenceTimeMillis = 0L,
        modelVersion = "1.0"
    )

    @Test
    fun identicalVectors_haveSimilarityOne() {
        val a = embedding(1f, 0f, 0f)
        val result = comparator.compare(a, embedding(1f, 0f, 0f))

        assertEquals(1.0f, result.similarityScore, 1e-6f)
        assertEquals(0.0f, result.distance, 1e-6f)
        assertTrue(result.matched)
        assertEquals(EmbeddingComparator.DEFAULT_MATCH_THRESHOLD, result.thresholdUsed, 0f)
    }

    @Test
    fun orthogonalVectors_haveSimilarityZero() {
        val result = comparator.compare(embedding(1f, 0f), embedding(0f, 1f))

        assertEquals(0.0f, result.similarityScore, 1e-6f)
        assertEquals(1.0f, result.distance, 1e-6f)
        assertFalse(result.matched)
    }

    @Test
    fun oppositeVectors_haveSimilarityMinusOne() {
        val result = comparator.compare(embedding(1f, 0f), embedding(-1f, 0f))

        assertEquals(-1.0f, result.similarityScore, 1e-6f)
        assertEquals(2.0f, result.distance, 1e-6f)
        assertFalse(result.matched)
    }

    @Test
    fun similarity_isScaleInvariant() {
        val result = comparator.compare(embedding(2f, 4f, 6f), embedding(1f, 2f, 3f))

        assertEquals(1.0f, result.similarityScore, 1e-6f)
    }

    @Test
    fun knownVectors_computeExpectedScore() {
        // dot = 1*3 + 2*2 + 3*1 = 10; norms = sqrt(14) each; sim = 10/14.
        val result = comparator.compare(embedding(1f, 2f, 3f), embedding(3f, 2f, 1f))

        assertEquals(10.0f / 14.0f, result.similarityScore, 1e-6f)
        assertEquals(1.0f - 10.0f / 14.0f, result.distance, 1e-6f)
    }

    @Test
    fun thresholdBoundary_isInclusive() {
        // a = [1,0]; b at exactly 41.4 deg -> cos = 0.75. matched must be true at threshold == 0.75.
        val atBoundary = embedding(0.75f, kotlin.math.sqrt(0.4375f))
        val on = comparator.compare(embedding(1f, 0f), atBoundary, threshold = 0.75f)
        assertEquals(0.75f, on.similarityScore, 1e-5f)
        assertTrue(on.matched)
        assertEquals(0.75f, on.thresholdUsed, 0f)

        // Below threshold -> not matched.
        val below = comparator.compare(embedding(1f, 0f), embedding(0.5f, 0.5f), threshold = 0.75f)
        assertFalse(below.matched)
    }

    @Test
    fun mismatchedVectorSizes_throwTypedError() {
        assertThrowsType(
            EmbeddingComparisonException.Type.MISMATCHED_VECTOR_SIZE
        ) { comparator.compare(embedding(1f, 2f), embedding(1f, 2f, 3f)) }
    }

    @Test
    fun emptyVector_throwsTypedError() {
        assertThrowsType(EmbeddingComparisonException.Type.EMPTY_VECTOR) {
            comparator.compare(embedding(), embedding(1f, 2f))
        }
    }

    @Test
    fun nonFiniteVector_throwsTypedError() {
        assertThrowsType(EmbeddingComparisonException.Type.NON_FINITE_VALUES) {
            comparator.compare(embedding(1f, Float.NaN), embedding(1f, 2f))
        }
        assertThrowsType(EmbeddingComparisonException.Type.NON_FINITE_VALUES) {
            comparator.compare(embedding(1f, Float.POSITIVE_INFINITY), embedding(1f, 2f))
        }
    }

    @Test
    fun zeroMagnitudeVector_throwsTypedError() {
        assertThrowsType(EmbeddingComparisonException.Type.ZERO_MAGNITUDE) {
            comparator.compare(embedding(0f, 0f), embedding(1f, 2f))
        }
    }

    @Test
    fun invalidThreshold_throwsTypedError() {
        assertThrowsType(EmbeddingComparisonException.Type.INVALID_THRESHOLD) {
            comparator.compare(embedding(1f), embedding(1f), threshold = 1.5f)
        }
        assertThrowsType(EmbeddingComparisonException.Type.INVALID_THRESHOLD) {
            comparator.compare(embedding(1f), embedding(1f), threshold = Float.NaN)
        }
    }

    private inline fun assertThrowsType(
        expected: EmbeddingComparisonException.Type,
        block: () -> Unit
    ) {
        try {
            block()
            fail("Expected EmbeddingComparisonException with type $expected")
        } catch (e: EmbeddingComparisonException) {
            assertEquals(expected, e.type)
        }
    }
}
