package com.smritilens.re_lens.core.memory.question

import com.smritilens.re_lens.data.local.entity.QuestionLogEntity
import com.smritilens.re_lens.domain.repository.QuestionLogRepository
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [RepeatedQuestionDetectorImpl] against a fake
 * [QuestionLogRepository]. The detector must only ever talk to the repository,
 * never the DAO, so a repository fake is the correct seam.
 */
class RepeatedQuestionDetectorTest {

    private val now: LocalDateTime = LocalDateTime.of(2026, 4, 15, 10, 30)

    private fun log(
        questionId: String,
        queryText: String,
        timestamp: LocalDateTime = now,
        repeatCount: Int = 0,
        lastAskedAt: LocalDateTime? = null
    ): QuestionLogEntity = QuestionLogEntity(
        questionId = questionId,
        queryText = queryText,
        queryKeywords = emptyList(),
        timestamp = timestamp,
        matchedMemoryId = null,
        repeatCount = repeatCount,
        lastAskedAt = lastAskedAt ?: timestamp
    )

    private fun detector(vararg logs: QuestionLogEntity): RepeatedQuestionDetector =
        RepeatedQuestionDetectorImpl(FakeQuestionLogRepository(logs.toList()))

    private fun atOffsetMinutes(minutes: Long): LocalDateTime = now.plusMinutes(minutes)

    @Test
    fun exactRepeat_withinWindow_isDetected() = runBlocking {
        val engine = detector(log("q1", "Where are my keys?"))

        val result = engine.detect("Where are my keys?", now)

        assertTrue(result.isRepeated)
        assertEquals("q1", result.matchedQuestionId)
        assertEquals("Where are my keys?", result.matchedQuery)
        assertEquals(1.0, result.similarityScore, 0.0)
        assertEquals(RepeatedQuestionDetector.DEFAULT_REPEAT_WINDOW_MILLIS, result.windowMillis)
    }

    @Test
    fun possiblyCaseDifference_isDetected() = runBlocking {
        val engine = detector(log("q", "Where Are My Keys?"))

        val result = engine.detect("where are MY KEYS", now)

        assertTrue(result.isRepeated)
        assertEquals(1.0, result.similarityScore, 0.0)
    }

    @Test
    fun punctuationDifference_isDetected() = runBlocking {
        val engine = detector(log("q", "where are my keys!"))

        val result = engine.detect("where... are my keys?", now)

        assertTrue(result.isRepeated)
        assertEquals(1.0, result.similarityScore, 0.0)
    }

    @Test
    fun whitespaceDifference_isDetected() = runBlocking {
        val engine = detector(log("q", "where are my keys"))

        val result = engine.detect("where   are\r\n  my\tkeys", now)

        assertTrue(result.isRepeated)
        assertEquals(1.0, result.similarityScore, 0.0)
    }

    @Test
    fun similarQuestion_meetsThreshold_isDetected() = runBlocking {
        val engine = detector(log("q", "keys are missing"))

        val result = engine.detect("where are my keys", now)

        // {keys} vs {keys, missing} => 1/2 = 0.5, default threshold 0.5 allows it.
        assertTrue(result.isRepeated)
        assertEquals("q", result.matchedQuestionId)
    }

    @Test
    fun differentQuestion_isNotRepeated() = runBlocking {
        val engine = detector(log("q", "where are my keys"))

        val result = engine.detect("what time is dinner", now)

        assertFalse(result.isRepeated)
        assertNull(result.matchedQuestionId)
        assertNull(result.matchedQuery)
        assertEquals(0.0, result.similarityScore, 0.0)
    }

    @Test
    fun questionOutsideWindow_isIgnored() = runBlocking {
        val engine = detector(
            log("old", "where are my keys", timestamp = atOffsetMinutes(-45)),
            log("recent", "where are my keys", timestamp = atOffsetMinutes(-5)),
        )

        val result = engine.detect("where are my keys", now)

        assertTrue(result.isRepeated)
        assertEquals("recent", result.matchedQuestionId)
    }

    @Test
    fun allCandidatesOutsideWindow_isNotRepeated() = runBlocking {
        val engine = detector(
            log("old", "where are my keys", timestamp = now.minusMinutes(11)),
        )

        val result = engine.detect("where are my keys", now)

        assertFalse(result.isRepeated)
        assertNull(result.matchedQuestionId)
    }

    @Test
    fun thresholdBoundary_inclusiveAtExactSimilarity() = runBlocking {
        val engine = detector(log("half-overlap", "keys happened"))

        val result = engine.detect("keys", now)

        // {keys} vs {keys, happened} => 1/2 = 0.5, default threshold 0.5 allows it.
        assertTrue(result.isRepeated)
        assertEquals(0.5, result.similarityScore, 0.0001)
    }

    @Test
    fun thresholdBoundary_belowThreshold_isNotRepeated() = runBlocking {
        val engine = detector(log("half-overlap", "keys happened"))

        val result = engine.detect("keys", now, similarityThreshold = 0.6)

        assertFalse(result.isRepeated)
        assertEquals(0.5, result.similarityScore, 0.0001)
    }

    @Test
    fun emptyQuestion_throwsTypedException() {
        val engine = detector()

        assertThrows(RepeatedQuestionException.EmptyQuery::class.java) {
            runBlocking { engine.detect("   ", now) }
        }
    }

    @Test
    fun stopWordsOnlyQuery_throwsTypedException() {
        val engine = detector(log("q", "where are my keys"))

        assertThrows(RepeatedQuestionException.EmptyQuery::class.java) {
            runBlocking { engine.detect("the and or my", now) }
        }
    }

    @Test
    fun stopWordNormalization_removesCommonWords() = runBlocking {
        val engine = detector(log("q", "The keys are in here"))

        val result = engine.detect("keys", now)

        // stored -> [keys]; the/are/in/here are all stop words.
        assertEquals(setOf("keys"), QuestionNormalization.normalizeToTokens("The keys are in here"))
        assertEquals(setOf("keys"), QuestionNormalization.normalizeToTokens("keys"))
        assertTrue(result.isRepeated)
        assertEquals(1.0, result.similarityScore, 0.0)
    }

    @Test
    fun multipleRecentQuestions_picksHighestSimilarity() = runBlocking {
        val engine = detector(
            log("dinner", "what time is dinner"),
            log("keys", "where are my keys"),
            log("wallet", "did you see my wallet"),
        )

        val result = engine.detect("keys", now)

        assertTrue(result.isRepeated)
        assertEquals("keys", result.matchedQuestionId)
    }

    @Test
    fun tieBreak_newestTimestampWins() = runBlocking {
        val engine = detector(
            log("older", "where are my keys", timestamp = atOffsetMinutes(-9)),
            log("newer", "where are my keys", timestamp = atOffsetMinutes(-1)),
        )

        val result = engine.detect("where are my keys", now)

        assertEquals("newer", result.matchedQuestionId)
    }

    @Test
    fun tieBreak_sameTimestamp_picksAscendingQuestionId() = runBlocking {
        val engine = detector(
            log("q-b", "where are my keys", timestamp = now),
            log("q-a", "where are my keys", timestamp = now),
        )

        val result = engine.detect("where are my keys", now)

        assertEquals("q-a", result.matchedQuestionId)
    }

    @Test
    fun existingRepeatCount_isReturned() = runBlocking {
        val engine = detector(log("q", "where are my keys", repeatCount = 3))

        val result = engine.detect("where are my keys", now)

        assertTrue(result.isRepeated)
        assertEquals(3, result.repeatCount)
    }

    @Test
    fun noPreviousQuestions_returnsNotRepeated() = runBlocking {
        val engine = detector()

        val result = engine.detect("where are my keys", now)

        assertFalse(result.isRepeated)
        assertNull(result.matchedQuestionId)
        assertEquals(0, result.repeatCount)
        assertEquals(0.0, result.similarityScore, 0.0)
    }

    @Test
    fun deterministicAcrossIdenticalInvocations() = runBlocking {
        val engine = detector(
            log("b", "where are my keys", timestamp = now),
            log("a", "what time is dinner", timestamp = atOffsetMinutes(-2)),
            log("c", "what happened to my keys", timestamp = atOffsetMinutes(-4)),
        )

        val first = engine.detect("where are my keys gone", now)
        val second = engine.detect("where are my keys gone", now)

        assertEquals(first, second)
        assertTrue(first.isRepeated)
        assertEquals("b", first.matchedQuestionId)
    }

    @Test
    fun futureTimestamp_isNotOlderThanWindow() = runBlocking {
        val engine = detector(log("future", "where are my keys", timestamp = atOffsetMinutes(5)))

        val result = engine.detect("where are my keys", now)

        assertTrue(result.isRepeated)
        assertEquals("future", result.matchedQuestionId)
    }

    @Test
    fun oldTimestamp_butRecentLastAskedAt_isEligible() = runBlocking {
        // Original ask fell out of the window, but a repeat refreshed lastAskedAt.
        val engine = detector(
            log(
                "q1",
                "where are my keys",
                timestamp = now.minusMinutes(11),
                lastAskedAt = now.minusMinutes(1),
            ),
        )

        val result = engine.detect("where are my keys", now)

        assertTrue(result.isRepeated)
        assertEquals("q1", result.matchedQuestionId)
    }

    @Test
    fun slidingWindow_chainAskInsideWindow_isDetected() = runBlocking {
        // t=0 original ask, t=9 repeat (lastAskedAt=9), ask again at t=11: the
        // t=9 ask is still inside the 10-minute window even though the original
        // timestamp at t=0 is outside it.
        val engine = detector(
            log(
                "q1",
                "where are my keys",
                timestamp = now.minusMinutes(11),
                lastAskedAt = now.minusMinutes(2),
            ),
        )

        val result = engine.detect("where are my keys", now)

        assertTrue(result.isRepeated)
        assertEquals("q1", result.matchedQuestionId)
    }

    @Test
    fun lastAskedAtExactlyAtCutoff_isInclusive() = runBlocking {
        val engine = detector(
            log(
                "q1",
                "where are my keys",
                timestamp = now.minusHours(1),
                lastAskedAt = now.minusNanos(
                    RepeatedQuestionDetector.DEFAULT_REPEAT_WINDOW_MILLIS * 1_000_000L
                ),
            ),
        )

        val result = engine.detect("where are my keys", now)

        assertTrue(result.isRepeated)
        assertEquals("q1", result.matchedQuestionId)
    }

    @Test
    fun lastAskedAtOutsideWindow_isNotRepeated() = runBlocking {
        val engine = detector(
            log(
                "q1",
                "where are my keys",
                timestamp = now.minusMinutes(1),
                lastAskedAt = now.minusMinutes(11),
            ),
        )

        val result = engine.detect("where are my keys", now)

        assertFalse(result.isRepeated)
        assertNull(result.matchedQuestionId)
    }

    @Test
    fun futureLastAskedAt_isNotOlderThanWindow() = runBlocking {
        val engine = detector(
            log(
                "q1",
                "where are my keys",
                timestamp = now.minusMinutes(30),
                lastAskedAt = atOffsetMinutes(5),
            ),
        )

        val result = engine.detect("where are my keys", now)

        assertTrue(result.isRepeated)
        assertEquals("q1", result.matchedQuestionId)
    }

    @Test
    fun tieBreak_mostRecentlyAskedWins() = runBlocking {
        val engine = detector(
            log(
                "older-ask",
                "where are my keys",
                timestamp = now.minusMinutes(2),
                lastAskedAt = now.minusMinutes(9),
            ),
            log(
                "recent-ask",
                "where are my keys",
                timestamp = now.minusMinutes(1),
                lastAskedAt = now.minusMinutes(1),
            ),
        )

        val result = engine.detect("where are my keys", now)

        assertEquals("recent-ask", result.matchedQuestionId)
    }

    @Test
    fun invalidThreshold_throwsTypedException() {
        val engine = detector()

        assertThrows(RepeatedQuestionException.InvalidThreshold::class.java) {
            runBlocking { engine.detect("keys", now, similarityThreshold = 1.5) }
        }
        assertThrows(RepeatedQuestionException.InvalidThreshold::class.java) {
            runBlocking { engine.detect("keys", now, similarityThreshold = -0.1) }
        }
    }

    @Test
    fun invalidWindow_throwsTypedException() {
        val engine = detector()

        assertThrows(RepeatedQuestionException.InvalidWindow::class.java) {
            runBlocking { engine.detect("where are my keys", now, repeatWindowMillis = 0L) }
        }
        assertThrows(RepeatedQuestionException.InvalidWindow::class.java) {
            runBlocking { engine.detect("where are my keys", now, repeatWindowMillis = -5_000L) }
        }
    }

    @Test
    fun emptyNormalizedTokenSet_isTreatedAsEmptyQuery() {
        val engine = detector(log("q", "where are my keys"))

        assertThrows(RepeatedQuestionException.EmptyQuery::class.java) {
            runBlocking { engine.detect("!!! ??? ...", now) }
        }
    }

    @Test
    fun windowBoundaryInclusive_ExactlyAtCutoff() = runBlocking {
        val engine = detector(
            log("q", "where are my keys", timestamp = now.minusNanos(
                RepeatedQuestionDetector.DEFAULT_REPEAT_WINDOW_MILLIS * 1_000_000L
            )),
        )

        val result = engine.detect("where are my keys", now)

        assertTrue(result.isRepeated)
        assertEquals("q", result.matchedQuestionId)
    }

    private class FakeQuestionLogRepository(
        private val initial: List<QuestionLogEntity>
    ) : QuestionLogRepository {

        private val logs = initial.toMutableList()

        override fun observeAll(): Flow<List<QuestionLogEntity>> = flowOf(logs.toList())

        override suspend fun getById(questionId: String): QuestionLogEntity? =
            logs.firstOrNull { it.questionId == questionId }

        override suspend fun insert(log: QuestionLogEntity): Long {
            logs += log
            return 0L
        }

        override suspend fun update(log: QuestionLogEntity) {
            val index = logs.indexOfFirst { it.questionId == log.questionId }
            if (index >= 0) logs[index] = log
        }

        override suspend fun delete(log: QuestionLogEntity) {
            logs.removeAll { it.questionId == log.questionId }
        }
    }
}