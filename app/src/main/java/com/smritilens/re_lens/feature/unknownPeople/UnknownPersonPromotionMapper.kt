package com.smritilens.re_lens.feature.unknownPeople

import com.smritilens.re_lens.core.model.CaptureAngle
import com.smritilens.re_lens.core.model.CaregiverStatus
import com.smritilens.re_lens.data.local.entity.FaceCaptureEntity
import com.smritilens.re_lens.data.local.entity.FaceEmbeddingEntity
import com.smritilens.re_lens.data.local.entity.PersonEntity
import com.smritilens.re_lens.data.local.entity.UnknownPersonEntity
import java.time.LocalDateTime

/**
 * Pure mapping from an approved [UnknownPersonEntity] to the three persisted
 * rows that promote it into the people gallery: a [PersonEntity], a
 * [FaceEmbeddingEntity] (the stored embedding is reused verbatim) and a
 * [FaceCaptureEntity]. No repository, DAO or Android type is touched, so every
 * rule here is JVM-testable without mocks.
 *
 * Unknown-person rows carry no capture-angle information, so the promoted
 * embedding and capture use [SYNTHESIZED_CAPTURE_ANGLE] as a documented
 * approximation; recognition works because the gallery scan is angle-agnostic.
 */
internal object UnknownPersonPromotionMapper {

    const val UNKNOWN_NAME_FALLBACK = "Unknown Person"
    const val UNSPECIFIED_RELATIONSHIP_FALLBACK = "Unspecified"
    val SYNTHESIZED_CAPTURE_ANGLE: CaptureAngle = CaptureAngle.FRONT

    /** Only caregiver-approved rows may be promoted. */
    fun isEligible(entity: UnknownPersonEntity): Boolean =
        entity.caregiverStatus == CaregiverStatus.APPROVED

    fun targetName(entity: UnknownPersonEntity): String =
        entity.caregiverLabel?.takeIf { it.isNotBlank() } ?: UNKNOWN_NAME_FALLBACK

    fun targetRelationship(entity: UnknownPersonEntity): String =
        entity.caregiverRelationship?.takeIf { it.isNotBlank() } ?: UNSPECIFIED_RELATIONSHIP_FALLBACK

    fun personEntity(
        entity: UnknownPersonEntity,
        personId: String,
        now: LocalDateTime
    ): PersonEntity = PersonEntity(
        personId = personId,
        name = targetName(entity),
        relationship = targetRelationship(entity),
        notes = null,
        snapshotPath = entity.snapshotPath.takeIf { it.isNotBlank() },
        highestConfidenceScore = entity.confidenceScore,
        isApprovedByCaregiver = true,
        createdAt = now,
        updatedAt = now
    )

    fun faceEmbeddingEntity(
        entity: UnknownPersonEntity,
        personId: String,
        embeddingId: String,
        now: LocalDateTime
    ): FaceEmbeddingEntity = FaceEmbeddingEntity(
        embeddingId = embeddingId,
        personId = personId,
        embedding = entity.faceEmbedding,
        captureAngle = SYNTHESIZED_CAPTURE_ANGLE,
        createdAt = now
    )

    fun faceCaptureEntity(
        entity: UnknownPersonEntity,
        personId: String,
        captureId: String,
        now: LocalDateTime
    ): FaceCaptureEntity = FaceCaptureEntity(
        captureId = captureId,
        personId = personId,
        captureAngle = SYNTHESIZED_CAPTURE_ANGLE,
        imagePath = entity.snapshotPath.takeIf { it.isNotBlank() } ?: "",
        createdAt = now
    )
}
