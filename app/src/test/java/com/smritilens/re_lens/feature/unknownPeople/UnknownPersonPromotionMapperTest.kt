package com.smritilens.re_lens.feature.unknownPeople

import com.smritilens.re_lens.core.model.CaptureAngle
import com.smritilens.re_lens.core.model.CaregiverStatus
import com.smritilens.re_lens.data.local.entity.UnknownPersonEntity
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [UnknownPersonPromotionMapper]. All target rows are built
 * from caller-supplied ids and a fixed timestamp so every assertion is
 * deterministic.
 */
class UnknownPersonPromotionMapperTest {

    @Test
    fun isEligible_requiresApprovedStatus() {
        assertTrue(
            UnknownPersonPromotionMapper.isEligible(
                unknownPerson(status = CaregiverStatus.APPROVED)
            )
        )
        assertFalse(
            UnknownPersonPromotionMapper.isEligible(
                unknownPerson(status = CaregiverStatus.UNREVIEWED)
            )
        )
        assertFalse(
            UnknownPersonPromotionMapper.isEligible(
                unknownPerson(status = CaregiverStatus.REJECTED)
            )
        )
    }

    @Test
    fun targetName_usesLabelWhenPresent() {
        val entity = unknownPerson(caregiverLabel = "Nurse Maria")

        assertEquals("Nurse Maria", UnknownPersonPromotionMapper.targetName(entity))
    }

    @Test
    fun targetName_fallsBackToUnknownPerson() {
        assertEquals(
            UnknownPersonPromotionMapper.UNKNOWN_NAME_FALLBACK,
            UnknownPersonPromotionMapper.targetName(unknownPerson(caregiverLabel = null))
        )
    }

    @Test
    fun targetName_blankLabelFallsBackToUnknownPerson() {
        val entity = unknownPerson(caregiverLabel = "   ")

        assertEquals(UnknownPersonPromotionMapper.UNKNOWN_NAME_FALLBACK, UnknownPersonPromotionMapper.targetName(entity))
    }

    @Test
    fun targetRelationship_usesValueWhenPresent() {
        val entity = unknownPerson(caregiverRelationship = "Neighbour")

        assertEquals("Neighbour", UnknownPersonPromotionMapper.targetRelationship(entity))
    }

    @Test
    fun targetRelationship_fallsBackToUnspecified() {
        assertEquals(
            UnknownPersonPromotionMapper.UNSPECIFIED_RELATIONSHIP_FALLBACK,
            UnknownPersonPromotionMapper.targetRelationship(unknownPerson(caregiverRelationship = null))
        )
    }

    @Test
    fun targetRelationship_blankValueFallsBackToUnspecified() {
        val entity = unknownPerson(caregiverRelationship = " ")

        assertEquals(
            UnknownPersonPromotionMapper.UNSPECIFIED_RELATIONSHIP_FALLBACK,
            UnknownPersonPromotionMapper.targetRelationship(entity)
        )
    }

    @Test
    fun personEntity_mapsAllFields() {
        val entity = unknownPerson(
            id = "u-1",
            caregiverLabel = "Nurse Maria",
            caregiverRelationship = "Caregiver",
            confidenceScore = 0.83f,
            snapshotPath = "/files/u-1.jpg"
        )

        val person = UnknownPersonPromotionMapper.personEntity(entity, PERSON_ID, NOW)

        assertEquals(PERSON_ID, person.personId)
        assertEquals("Nurse Maria", person.name)
        assertEquals("Caregiver", person.relationship)
        assertNull(person.notes)
        assertEquals("/files/u-1.jpg", person.snapshotPath)
        assertEquals(0.83f, person.highestConfidenceScore!!)
        assertTrue(person.isApprovedByCaregiver)
        assertEquals(NOW, person.createdAt)
        assertEquals(NOW, person.updatedAt)
    }

    @Test
    fun personEntity_blankSnapshotBecomesNull() {
        val entity = unknownPerson(snapshotPath = " ")

        val person = UnknownPersonPromotionMapper.personEntity(entity, PERSON_ID, NOW)

        assertNull(person.snapshotPath)
    }

    @Test
    fun faceEmbeddingEntity_preservesEmbeddingVerbatim() {
        val entity = unknownPerson(id = "u-1")

        val embedding = UnknownPersonPromotionMapper.faceEmbeddingEntity(
            entity,
            PERSON_ID,
            EMBEDDING_ID,
            NOW
        )

        assertSame(
            "The stored embedding must be reused directly, not copied",
            entity.faceEmbedding,
            embedding.embedding
        )
        assertEquals(EMBEDDING_ID, embedding.embeddingId)
        assertEquals(PERSON_ID, embedding.personId)
        assertEquals(CaptureAngle.FRONT, embedding.captureAngle)
        assertEquals(NOW, embedding.createdAt)
    }

    @Test
    fun faceCaptureEntity_mapsSnapshotToImagePath() {
        val entity = unknownPerson(id = "u-1", snapshotPath = "/files/u-1.jpg")

        val capture = UnknownPersonPromotionMapper.faceCaptureEntity(entity, PERSON_ID, CAPTURE_ID, NOW)

        assertEquals(CAPTURE_ID, capture.captureId)
        assertEquals(PERSON_ID, capture.personId)
        assertEquals("/files/u-1.jpg", capture.imagePath)
        assertEquals(CaptureAngle.FRONT, capture.captureAngle)
        assertEquals(NOW, capture.createdAt)
    }

    @Test
    fun faceCaptureEntity_blankSnapshotFallsBackToEmptyPath() {
        val entity = unknownPerson(snapshotPath = " ")

        val capture = UnknownPersonPromotionMapper.faceCaptureEntity(entity, PERSON_ID, CAPTURE_ID, NOW)

        assertEquals("", capture.imagePath)
    }

    @Test
    fun synthesizedCaptureAngleIsFront() {
        assertEquals(CaptureAngle.FRONT, UnknownPersonPromotionMapper.SYNTHESIZED_CAPTURE_ANGLE)
    }

    @Test
    fun mappingIsDeterministicForSameInputs() {
        val entity = unknownPerson(id = "u-1", caregiverLabel = "Aunt", caregiverRelationship = "Family")

        assertEquals(
            UnknownPersonPromotionMapper.personEntity(entity, PERSON_ID, NOW),
            UnknownPersonPromotionMapper.personEntity(entity, PERSON_ID, NOW)
        )
    }

    private fun unknownPerson(
        id: String = "u-1",
        status: CaregiverStatus = CaregiverStatus.APPROVED,
        confidenceScore: Float = 0.72f,
        snapshotPath: String = "/files/$id.jpg",
        caregiverLabel: String? = "Aunt Priya",
        caregiverRelationship: String? = "Family"
    ): UnknownPersonEntity = UnknownPersonEntity(
        unknownPersonId = id,
        snapshotPath = snapshotPath,
        faceEmbedding = floatArrayOf(0.1f, 0.2f, 0.3f),
        conversationSummary = null,
        contextKeywords = emptyList(),
        confidenceScore = confidenceScore,
        createdAt = LocalDateTime.of(2026, 2, 14, 9, 5),
        caregiverStatus = status,
        caregiverLabel = caregiverLabel,
        caregiverRelationship = caregiverRelationship
    )

    private companion object {
        val NOW = LocalDateTime.of(2026, 3, 10, 9, 30)
        const val PERSON_ID = "p-1"
        const val EMBEDDING_ID = "e-1"
        const val CAPTURE_ID = "c-1"
    }
}
