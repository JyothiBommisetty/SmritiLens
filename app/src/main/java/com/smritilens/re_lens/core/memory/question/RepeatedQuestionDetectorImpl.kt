package com.smritilens.re_lens.core.memory.question

import com.smritilens.re_lens.data.local.entity.QuestionLogEntity
import com.smritilens.re_lens.domain.repository.QuestionLogRepository
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Default [RepeatedQuestionDetector] implementation.
 *
 * The engine is read-only with respect to storage: it reads recent question
 * logs through [QuestionLogRepository.observeAll] and never writes. It always
 * queries the repository, never the DAO.
 *
 * Eligibility uses a sliding window anchored on [QuestionLogEntity.lastAskedAt]
 * (not `timestamp`): a row whose most recent ask is inside the window is a
 * candidate even when its original `timestamp` has fallen out of it, so a chain
 * of repeated asks stays detectable as long as each next ask follows the
 * previous one within the window.
 */
class RepeatedQuestionDetectorImpl @Inject constructor(
    private val questionLogRepository: QuestionLogRepository
) : RepeatedQuestionDetector {

    override suspend fun detect(
        queryText: String,
        currentTime: LocalDateTime,
        repeatWindowMillis: Long,
        similarityThreshold: Double
    ): RepeatedQuestionResult = withContext(Dispatchers.Default) {
        if (repeatWindowMillis <= 0) {
            throw RepeatedQuestionException.InvalidWindow(repeatWindowMillis)
        }
        if (similarityThreshold < 0.0 || similarityThreshold > 1.0) {
            throw RepeatedQuestionException.InvalidThreshold(similarityThreshold)
        }

        val normalizedQuery = QuestionNormalization.normalizedQuery(queryText)
        val incomingTokens = QuestionNormalization.normalizeToTokens(queryText)
        if (incomingTokens.isEmpty()) {
            throw RepeatedQuestionException.EmptyQuery(queryText)
        }

        val cutoff = currentTime.minus(repeatWindowMillis, ChronoUnit.MILLIS)
        val eligible = questionLogRepository.observeAll()
            .first()
            .filter { !it.lastAskedAt.isBefore(cutoff) }

        val best = eligible
            .map { log -> log to jaccard(incomingTokens, tokensOf(log)) }
            .sortedWith(
                compareByDescending<Pair<QuestionLogEntity, Double>> { it.second }
                    .thenByDescending { it.first.lastAskedAt }
                    .thenBy { it.first.questionId }
            )
            .firstOrNull()

        val bestScore = best?.second ?: 0.0
        val matched = best?.takeIf { it.second >= similarityThreshold }?.first

        RepeatedQuestionResult(
            isRepeated = matched != null,
            normalizedQuery = normalizedQuery,
            matchedQuestionId = matched?.questionId,
            matchedQuery = matched?.queryText,
            similarityScore = bestScore,
            repeatCount = matched?.repeatCount ?: 0,
            windowMillis = repeatWindowMillis
        )
    }

    private fun tokensOf(log: QuestionLogEntity): Set<String> =
        QuestionNormalization.normalizeToTokens(log.queryText)

    /**
     * Token-set Jaccard similarity: `|A ∩ B| / |A ∪ B|`. Returns `0.0` when
     * either side is empty (no meaningful overlap), never `NaN`/`Infinity`.
     */
    private fun jaccard(a: Set<String>, b: Set<String>): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        val intersection = a.intersect(b).size
        val union = a.size + b.size - intersection
        return if (union == 0) 0.0 else intersection.toDouble() / union
    }
}