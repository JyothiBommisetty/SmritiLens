package com.smritilens.re_lens.core.memory.question

import com.smritilens.re_lens.data.local.entity.QuestionLogEntity
import com.smritilens.re_lens.domain.repository.QuestionLogRepository
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/**
 * Outcome of a [QuestionLogger.log] attempt.
 *
 * @property LoggedNew the query did not repeat a recent question; a new
 *   `question_logs` row was inserted.
 * @property RepeatLogged the query repeated a recent question; the matched row
 *   was updated in place, [repeatCount] is its new count, and [matchedQuery] is
 *   the stored query text of the matched row (available for gentle UI context).
 * @property Skipped the query normalized to no meaningful content (blank or
 *   stop-words-only); nothing was persisted.
 * @property Failed a repository/detector failure; nothing was persisted. The
 *   caller must treat this as best-effort and never surface it to the patient.
 */
sealed interface QuestionLogOutcome {
    data object LoggedNew : QuestionLogOutcome
    data class RepeatLogged(
        val repeatCount: Int,
        val matchedQuery: String? = null
    ) : QuestionLogOutcome
    data object Skipped : QuestionLogOutcome
    data object Failed : QuestionLogOutcome
}

/**
 * Application seam that records each patient question into `question_logs`
 * through [QuestionLogRepository] (never the DAO), classifying it with
 * [RepeatedQuestionDetector].
 *
 * A query that [RepeatedQuestionDetector.detect] classifies as a repeat updates
 * the matched row in place: [QuestionLogEntity.repeatCount] increments,
 * [QuestionLogEntity.lastAskedAt] refreshes to the supplied [currentTime], and
 * [QuestionLogEntity.matchedMemoryId] updates to the supplied match whenever one
 * is provided (otherwise the existing value is preserved). No second row is ever
 * inserted for a repeat. Any other query inserts a new row whose
 * [QuestionLogEntity.queryText] is the detector's normalized query,
 * [QuestionLogEntity.queryKeywords] are the sorted normalized tokens,
 * [QuestionLogEntity.repeatCount] is `0`, and `timestamp`/`lastAskedAt` are the
 * supplied [currentTime].
 *
 * [currentTime] is always supplied by the caller — never wall-clock inside this
 * class — so the repeat-window check and the persisted timestamps share one
 * instant. [CancellationException] is rethrown unchanged; every other failure is
 * normalized to [QuestionLogOutcome.Failed] so no platform or exception details
 * reach the UI.
 */
class QuestionLogger @Inject constructor(
    private val questionLogRepository: QuestionLogRepository,
    private val repeatedQuestionDetector: RepeatedQuestionDetector
) {
    private var idGenerator: () -> String = { UUID.randomUUID().toString() }

    /**
     * Test-only constructor that pins [idGenerator] so new rows are
     * deterministic. Production always uses the [@Inject] constructor and the
     * UUID default above.
     */
    constructor(
        questionLogRepository: QuestionLogRepository,
        repeatedQuestionDetector: RepeatedQuestionDetector,
        idGenerator: () -> String
    ) : this(questionLogRepository, repeatedQuestionDetector) {
        this.idGenerator = idGenerator
    }

    /**
     * Classifies and records [queryText], returning a typed outcome.
     *
     * @param currentTime the instant of the ask, used both for the repeat-window
     *   check and the persisted `lastAskedAt`/`timestamp` values.
     * @param matchedMemoryId the top search result's memory id, or `null` when
     *   the search produced no results.
     */
    suspend fun log(
        queryText: String,
        currentTime: LocalDateTime,
        matchedMemoryId: String?
    ): QuestionLogOutcome {
        return try {
            val detection = repeatedQuestionDetector.detect(queryText, currentTime)
            val matchedId = detection.matchedQuestionId
            if (detection.isRepeated && matchedId != null) {
                recordRepeat(detection, currentTime, matchedMemoryId)
            } else {
                recordNew(detection, queryText, currentTime, matchedMemoryId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: RepeatedQuestionException.EmptyQuery) {
            QuestionLogOutcome.Skipped
        } catch (e: Exception) {
            QuestionLogOutcome.Failed
        }
    }

    private suspend fun recordRepeat(
        detection: RepeatedQuestionResult,
        currentTime: LocalDateTime,
        matchedMemoryId: String?
    ): QuestionLogOutcome {
        val matchedQuestionId = detection.matchedQuestionId
            ?: return QuestionLogOutcome.Failed
        val existing = questionLogRepository.getById(matchedQuestionId)
            ?: return QuestionLogOutcome.Failed
        val updated = existing.copy(
            repeatCount = existing.repeatCount + 1,
            lastAskedAt = currentTime,
            matchedMemoryId = matchedMemoryId ?: existing.matchedMemoryId
        )
        questionLogRepository.update(updated)
        return QuestionLogOutcome.RepeatLogged(updated.repeatCount, detection.matchedQuery)
    }

    private suspend fun recordNew(
        detection: RepeatedQuestionResult,
        queryText: String,
        currentTime: LocalDateTime,
        matchedMemoryId: String?
    ): QuestionLogOutcome {
        questionLogRepository.insert(
            QuestionLogEntity(
                questionId = idGenerator(),
                queryText = detection.normalizedQuery,
                queryKeywords = QuestionNormalization.normalizeToTokens(queryText).sorted(),
                timestamp = currentTime,
                matchedMemoryId = matchedMemoryId,
                repeatCount = 0,
                lastAskedAt = currentTime
            )
        )
        return QuestionLogOutcome.LoggedNew
    }
}
