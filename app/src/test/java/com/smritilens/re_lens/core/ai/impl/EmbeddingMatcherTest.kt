package com.smritilens.re_lens.core.ai.impl

import com.smritilens.re_lens.core.model.CaptureAngle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbeddingMatcherTest {

    private val matcher = EmbeddingMatcher(matchThreshold = 0.5f)

    private fun vectorOf(vararg values: Float): FloatArray = floatArrayOf(*values)

    @Test
    fun `cosine similarity of identical vectors is one`() {
        val v = vectorOf(1f, 2f, 3f)
        assertEquals(1f, matcher.cosineSimilarity(v, v)!!, 1e-6f)
    }

    @Test
    fun `cosine similarity of orthogonal vectors is zero`() {
        val a = vectorOf(1f, 0f)
        val b = vectorOf(0f, 1f)
        assertEquals(0f, matcher.cosineSimilarity(a, b)!!, 1e-6f)
    }

    @Test
    fun `cosine similarity of opposite vectors is minus one`() {
        val a = vectorOf(1f, 2f)
        val b = vectorOf(-1f, -2f)
        assertEquals(-1f, matcher.cosineSimilarity(a, b)!!, 1e-6f)
    }

    @Test
    fun `cosine similarity is null for length mismatch`() {
        assertNull(matcher.cosineSimilarity(vectorOf(1f), vectorOf(1f, 2f)))
    }

    @Test
    fun `cosine similarity is null for non-finite inputs`() {
        val nan = vectorOf(Float.NaN, 1f)
        val inf = vectorOf(Float.POSITIVE_INFINITY, 1f)
        assertNull(matcher.cosineSimilarity(nan, vectorOf(1f, 1f)))
        assertNull(matcher.cosineSimilarity(inf, vectorOf(1f, 1f)))
    }

    @Test
    fun `cosine similarity is null for zero-norm inputs`() {
        assertNull(matcher.cosineSimilarity(vectorOf(0f, 0f), vectorOf(1f, 1f)))
        assertNull(matcher.cosineSimilarity(vectorOf(1f, 1f), vectorOf(0f, 0f)))
    }

    @Test
    fun `isUsable rejects empty, non-finite and zero-norm vectors`() {
        assertFalse(matcher.isUsable(FloatArray(0)))
        assertFalse(matcher.isUsable(vectorOf(Float.NaN, 1f)))
        assertFalse(matcher.isUsable(vectorOf(Float.NEGATIVE_INFINITY, 1f)))
        assertFalse(matcher.isUsable(vectorOf(0f, 0f)))
        assertTrue(matcher.isUsable(vectorOf(1f, 2f)))
    }

    @Test
    fun `bestMatch returns the highest-scoring candidate`() {
        val query = vectorOf(1f, 0f)
        val result = matcher.bestMatch(
            query,
            listOf(
                EmbeddingMatcher.Candidate("p-1", CaptureAngle.FRONT, vectorOf(1f, 0f)),
                EmbeddingMatcher.Candidate("p-2", CaptureAngle.LEFT, vectorOf(0f, 1f))
            ).asSequence()
        )
        assertEquals("p-1", result!!.personId)
        assertEquals(CaptureAngle.FRONT, result.captureAngle)
        assertEquals(1f, result.cosine, 1e-6f)
    }

    @Test
    fun `bestMatch skips corrupt rows without failing the scan`() {
        val query = vectorOf(1f, 0f)
        val result = matcher.bestMatch(
            query,
            listOf(
                EmbeddingMatcher.Candidate("corrupt-len", CaptureAngle.FRONT, vectorOf(1f)),
                EmbeddingMatcher.Candidate("corrupt-nan", CaptureAngle.FRONT, vectorOf(Float.NaN, 1f)),
                EmbeddingMatcher.Candidate("good", CaptureAngle.RIGHT, vectorOf(1f, 0f))
            ).asSequence()
        )
        assertEquals("good", result!!.personId)
        assertEquals(1f, result.cosine, 1e-6f)
    }

    @Test
    fun `bestMatch is null for an empty gallery`() {
        assertNull(matcher.bestMatch(vectorOf(1f, 0f), emptySequence()))
    }

    @Test
    fun `threshold decision is inclusive at the boundary`() {
        val at = EmbeddingMatcher.MatchResult("p", null, 0.5f)
        val below = EmbeddingMatcher.MatchResult("p", null, 0.4999f)
        val above = EmbeddingMatcher.MatchResult("p", null, 0.5001f)
        assertTrue(matcher.isAboveThreshold(at))
        assertFalse(matcher.isAboveThreshold(below))
        assertTrue(matcher.isAboveThreshold(above))
    }

    @Test
    fun `equivalence - brute force scan and matcher agree on the winner`() {
        val query = vectorOf(1f, 2f, 3f, 4f)
        val candidates = listOf(
            EmbeddingMatcher.Candidate("a", CaptureAngle.FRONT, vectorOf(1f, 1f, 1f, 1f)),
            EmbeddingMatcher.Candidate("b", CaptureAngle.LEFT, vectorOf(4f, 3f, 2f, 1f)),
            EmbeddingMatcher.Candidate("c", CaptureAngle.RIGHT, vectorOf(0f, 0f, 0f, 0f))
        ).asSequence()

        val fromMatcher = matcher.bestMatch(query, candidates)
        val fromBruteForce = candidates
            .mapNotNull { c -> matcher.cosineSimilarity(query, c.embedding)?.let { c.personId to it } }
            .maxByOrNull { it.second }

        assertEquals(fromBruteForce!!.first, fromMatcher!!.personId)
        assertEquals(fromBruteForce.second, fromMatcher.cosine, 1e-6f)
    }
}
