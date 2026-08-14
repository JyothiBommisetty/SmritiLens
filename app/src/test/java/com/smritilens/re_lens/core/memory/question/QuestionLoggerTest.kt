package com.smritilens.re_lens.core.memory.question

import com.smritilens.re_lens.data.local.entity.QuestionLogEntity
import com.smritilens.re_lens.domain.repository.QuestionLogRepository
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [QuestionLogger] against a fake [QuestionLogRepository]
 * and the real, deterministic [RepeatedQuestionDetectorImpl]. The logger must
 * speak only through the repository, never the DAO, so a repository fake is the
 * correct seam.
 */
class QuestionLoggerTest {

    private val now: LocalDateTime = LocalDateTime.of(2026, 5, 1, 9, 15)

    private fun existingLog(
        questionId: String = "log-1",
        queryText: String = "keys",
        timestamp: LocalDateTime = now,
        matchedMemoryId: String? = null,
        repeatCount: Int = 0,
        lastAskedAt: LocalDateTime? = null
    ): QuestionLogEntity = QuestionLogEntity(
        questionId = questionId,
        queryText = queryText,
        queryKeywords = listOf(queryText),
        timestamp = timestamp,
        matchedMemoryId = matchedMemoryId,
        repeatCount = repeatCount,
        lastAskedAt = lastAskedAt ?: timestamp
    )

    private fun logger(
        repo: FakeQuestionLogRepository,
        idGenerator: () -> String = { "generated-id" }
    ): QuestionLogger =
        QuestionLogger(repo, RepeatedQuestionDetectorImpl(repo), idGenerator)

    @Test
    fun newQuestion_insertsRow() = runBlocking {
        val repo = FakeQuestionLogRepository()

        val result = logger(repo).log("Where are my keys?", now, matchedMemoryId = "mem-1")

        assertEquals(QuestionLogOutcome.LoggedNew, result)
        assertEquals(1, repo.inserted.size)
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun newQuestion_usesGeneratedId() = runBlocking {
        val repo = FakeQuestionLogRepository()

        logger(repo, idGenerator = { "custom-question-id" })
            .log("Where are my keys?", now, matchedMemoryId = null)

        assertEquals("custom-question-id", repo.inserted.single().questionId)
    }

    @Test
    fun newQuestion_repeatCountIsZero() = runBlocking {
        val repo = FakeQuestionLogRepository()

        logger(repo).log("Where are my keys?", now, matchedMemoryId = null)

        assertEquals(0, repo.inserted.single().repeatCount)
    }

    @Test
    fun newQuestion_lastAskedAtMatchesCurrentTime() = runBlocking {
        val repo = FakeQuestionLogRepository()

        logger(repo).log("Where are my keys?", now, matchedMemoryId = null)

        assertEquals(now, repo.inserted.single().lastAskedAt)
        assertEquals(now, repo.inserted.single().timestamp)
    }

    @Test
    fun newQuestion_storesMatchedMemoryId() = runBlocking {
        val repo = FakeQuestionLogRepository()

        logger(repo).log("Where are my keys?", now, matchedMemoryId = "mem-7")

        assertEquals("mem-7", repo.inserted.single().matchedMemoryId)
    }

    @Test
    fun newQuestion_storesNormalizedQueryAndSortedKeywords() = runBlocking {
        val repo = FakeQuestionLogRepository()

        logger(repo).log("Where did I put my glasses and keys?", now, matchedMemoryId = null)

        assertEquals("put glasses keys", repo.inserted.single().queryText)
        assertEquals(listOf("glasses", "keys", "put"), repo.inserted.single().queryKeywords)
    }

    @Test
    fun repeatedQuestion_updatesMatchedRowInPlace() = runBlocking {
        val repo = FakeQuestionLogRepository(listOf(existingLog(questionId = "log-1")))

        val result = logger(repo).log("where are my keys", now.plusMinutes(1), matchedMemoryId = "mem-2")

        assertEquals(QuestionLogOutcome.RepeatLogged(1, "keys"), result)
        assertTrue(repo.inserted.isEmpty())
        assertEquals("log-1", repo.updated.single().questionId)
    }

    @Test
    fun repeatedQuestion_carriesMatchedQuery() = runBlocking {
        val repo = FakeQuestionLogRepository(
            listOf(existingLog(questionId = "log-1", queryText = "where are the keys"))
        )

        val result = logger(repo).log("where are my keys", now.plusMinutes(1), matchedMemoryId = null)

        assertTrue(result is QuestionLogOutcome.RepeatLogged)
        assertEquals("where are the keys", (result as QuestionLogOutcome.RepeatLogged).matchedQuery)
    }

    @Test
    fun repeatedQuestion_incrementsRepeatCount() = runBlocking {
        val repo = FakeQuestionLogRepository(
            listOf(existingLog(questionId = "log-1", repeatCount = 2))
        )

        val result = logger(repo).log("where are my keys", now.plusMinutes(1), matchedMemoryId = null)

        assertEquals(QuestionLogOutcome.RepeatLogged(3, "keys"), result)
        assertEquals(3, repo.updated.single().repeatCount)
    }

    @Test
    fun repeatedQuestion_refreshesLastAskedAt() = runBlocking {
        val repo = FakeQuestionLogRepository(listOf(existingLog(questionId = "log-1")))
        val askedAt = now.plusMinutes(2)

        logger(repo).log("where are my keys", askedAt, matchedMemoryId = null)

        assertEquals(askedAt, repo.updated.single().lastAskedAt)
        assertEquals(now, repo.updated.single().timestamp)
    }

    @Test
    fun repeatedQuestion_updatesMatchedMemoryIdWhenProvided() = runBlocking {
        val repo = FakeQuestionLogRepository(
            listOf(existingLog(questionId = "log-1", matchedMemoryId = "mem-old"))
        )

        logger(repo).log("where are my keys", now.plusMinutes(1), matchedMemoryId = "mem-new")

        assertEquals("mem-new", repo.updated.single().matchedMemoryId)
    }

    @Test
    fun repeatedQuestion_preservesMatchedMemoryIdWhenNoneProvided() = runBlocking {
        val repo = FakeQuestionLogRepository(
            listOf(existingLog(questionId = "log-1", matchedMemoryId = "mem-old"))
        )

        logger(repo).log("where are my keys", now.plusMinutes(1), matchedMemoryId = null)

        assertEquals("mem-old", repo.updated.single().matchedMemoryId)
    }

    @Test
    fun questionOutsideRepeatWindow_isLoggedAsNew() = runBlocking {
        val repo = FakeQuestionLogRepository(
            listOf(existingLog(queryText = "where are my keys", timestamp = now.minusMinutes(11)))
        )

        val result = logger(repo).log("where are my keys", now, matchedMemoryId = null)

        assertEquals(QuestionLogOutcome.LoggedNew, result)
        assertEquals(1, repo.inserted.size)
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun slidingWindow_timestampOutsideButLastAskInside_isLoggedAsRepeat() = runBlocking {
        val repo = FakeQuestionLogRepository(
            listOf(
                existingLog(
                    questionId = "log-1",
                    queryText = "where are my keys",
                    timestamp = now.minusMinutes(11),
                    lastAskedAt = now.minusMinutes(2),
                )
            )
        )

        val result = logger(repo).log("where are my keys", now, matchedMemoryId = null)

        assertEquals(QuestionLogOutcome.RepeatLogged(1, "where are my keys"), result)
        assertTrue(repo.inserted.isEmpty())
        assertEquals(1, repo.updated.size)
        assertEquals(now, repo.updated.single().lastAskedAt)
    }

    @Test
    fun staleLastAskedAt_outsideWindow_isLoggedAsNew() = runBlocking {
        val repo = FakeQuestionLogRepository(
            listOf(
                existingLog(
                    questionId = "log-1",
                    queryText = "where are my keys",
                    timestamp = now.minusMinutes(1),
                    lastAskedAt = now.minusMinutes(11),
                )
            )
        )

        val result = logger(repo).log("where are my keys", now, matchedMemoryId = null)

        assertEquals(QuestionLogOutcome.LoggedNew, result)
        assertEquals(1, repo.inserted.size)
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun blankQuery_isSkippedWithoutWrite() = runBlocking {
        val repo = FakeQuestionLogRepository()

        val result = logger(repo).log("   ", now, matchedMemoryId = null)

        assertEquals(QuestionLogOutcome.Skipped, result)
        assertTrue(repo.inserted.isEmpty())
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun stopWordsOnlyQuery_isSkippedWithoutWrite() = runBlocking {
        val repo = FakeQuestionLogRepository()

        val result = logger(repo).log("where is my", now, matchedMemoryId = null)

        assertEquals(QuestionLogOutcome.Skipped, result)
        assertTrue(repo.inserted.isEmpty())
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun insertFailure_isBestEffortFailed() = runBlocking {
        val repo = FakeQuestionLogRepository().apply { failWrites = true }

        val result = logger(repo).log("Where are my keys?", now, matchedMemoryId = null)

        assertEquals(QuestionLogOutcome.Failed, result)
        assertTrue(repo.inserted.isEmpty())
    }

    @Test
    fun readFailureOnRepeat_isBestEffortFailed() = runBlocking {
        val repo = FakeQuestionLogRepository(listOf(existingLog())).apply { failReads = true }

        val result = logger(repo).log("where are my keys", now.plusMinutes(1), matchedMemoryId = null)

        assertEquals(QuestionLogOutcome.Failed, result)
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun updateFailureOnRepeat_isBestEffortFailed() = runBlocking {
        val repo = FakeQuestionLogRepository(listOf(existingLog())).apply { failWrites = true }

        val result = logger(repo).log("where are my keys", now.plusMinutes(1), matchedMemoryId = null)

        assertEquals(QuestionLogOutcome.Failed, result)
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun cancellationException_isRethrownUnchanged() {
        val repo = FakeQuestionLogRepository().apply { throwCancellation = true }

        assertThrows(CancellationException::class.java) {
            runBlocking { logger(repo).log("Where are my keys?", now, matchedMemoryId = null) }
        }
    }

    private class FakeQuestionLogRepository(
        initial: List<QuestionLogEntity> = emptyList()
    ) : QuestionLogRepository {

        val logs = initial.toMutableList()
        val inserted = mutableListOf<QuestionLogEntity>()
        val updated = mutableListOf<QuestionLogEntity>()
        var failReads = false
        var failWrites = false
        var throwCancellation = false

        private val logsFlow = MutableStateFlow(initial)

        override fun observeAll(): Flow<List<QuestionLogEntity>> = logsFlow

        override suspend fun getById(questionId: String): QuestionLogEntity? {
            if (throwCancellation) throw CancellationException("cancelled")
            if (failReads) throw RuntimeException("read failure")
            return logs.firstOrNull { it.questionId == questionId }
        }

        override suspend fun insert(log: QuestionLogEntity): Long {
            if (throwCancellation) throw CancellationException("cancelled")
            if (failWrites) throw RuntimeException("write failure")
            logs += log
            inserted += log
            logsFlow.value = logs.toList()
            return 1L
        }

        override suspend fun update(log: QuestionLogEntity) {
            if (throwCancellation) throw CancellationException("cancelled")
            if (failWrites) throw RuntimeException("write failure")
            val index = logs.indexOfFirst { it.questionId == log.questionId }
            if (index >= 0) logs[index] = log
            updated += log
            logsFlow.value = logs.toList()
        }

        override suspend fun delete(log: QuestionLogEntity) {
            logs.removeAll { it.questionId == log.questionId }
            logsFlow.value = logs.toList()
        }
    }
}
