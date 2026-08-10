package com.smritilens.re_lens.feature.unknownPeople

import com.smritilens.re_lens.core.model.CaregiverStatus
import com.smritilens.re_lens.data.local.entity.UnknownPersonEntity
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure mapping from persisted [UnknownPersonEntity]s to the review screen's
 * display items, plus the deterministic [unreviewedQueue] selector used to
 * build the active review queue. Only display-safe fields cross this boundary:
 * the embedding, the DAO/repository and all raw persistence details stay
 * behind it and never reach the Composable.
 */
internal object UnknownPeopleReviewMapper {

    /**
     * Selects the rows that still belong in the active review queue and
     * orders them newest first (ties broken by id so the result is
     * deterministic regardless of input order).
     */
    fun unreviewedQueue(entities: List<UnknownPersonEntity>): List<UnknownPersonEntity> =
        entities
            .filter { it.caregiverStatus == CaregiverStatus.UNREVIEWED }
            .sortedWith(
                compareByDescending<UnknownPersonEntity> { it.createdAt }
                    .thenBy { it.unknownPersonId }
            )

    /**
     * Selects the rows the caregiver has approved but not yet promoted into the
     * people gallery, newest first (ties broken by id for determinism).
     */
    fun approvedQueue(entities: List<UnknownPersonEntity>): List<UnknownPersonEntity> =
        entities
            .filter { it.caregiverStatus == CaregiverStatus.APPROVED }
            .sortedWith(
                compareByDescending<UnknownPersonEntity> { it.createdAt }
                    .thenBy { it.unknownPersonId }
            )

    fun toItem(entity: UnknownPersonEntity): UnknownPeopleReviewUiState.UnknownPersonItem =
        UnknownPeopleReviewUiState.UnknownPersonItem(
            id = entity.unknownPersonId,
            displayName = entity.caregiverLabel?.takeIf { it.isNotBlank() }
                ?: UNKNOWN_NAME_FALLBACK,
            confidenceText = confidenceText(entity.confidenceScore),
            createdDateText = entity.createdAt.format(
                DateTimeFormatter.ofPattern(DATE_PATTERN, Locale.getDefault())
            ),
            caregiverLabel = entity.caregiverLabel?.takeIf { it.isNotBlank() },
            caregiverRelationship = entity.caregiverRelationship?.takeIf { it.isNotBlank() },
            status = entity.caregiverStatus,
            snapshotPath = entity.snapshotPath.takeIf { it.isNotBlank() }
        )

    fun confidenceText(score: Float): String {
        val percent = (score * 100).coerceIn(0f, 100f).roundToInt()
        return "$percent% confidence"
    }

    private const val UNKNOWN_NAME_FALLBACK = "Unknown person"
    private const val DATE_PATTERN = "MMMM d, yyyy"
}
