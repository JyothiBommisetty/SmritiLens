package com.smritilens.re_lens.feature.unknownPeople

import com.smritilens.re_lens.core.model.CaregiverStatus
import com.smritilens.re_lens.data.local.entity.UnknownPersonEntity
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [UnknownPeopleReviewMapper]. The expected date text is
 * derived from the same locale-aware `MMMM d, yyyy` pattern so assertions are
 * deterministic under any default locale.
 */
class UnknownPeopleReviewMapperTest {

    @Test
    fun mapsAllFieldsToItem() {
        val entity = unknownPerson(
            id = "u-1",
            createdAt = LocalDateTime.of(2026, 2, 14, 9, 5),
            confidenceScore = 0.54f,
            snapshotPath = "/files/u-1.jpg"
        )

        val item = UnknownPeopleReviewMapper.toItem(entity)

        assertEquals("u-1", item.id)
        assertEquals("Unknown person", item.displayName)
        assertEquals("54% confidence", item.confidenceText)
        assertEquals(expectedDateText(2026, 2, 14), item.createdDateText)
        assertNull(item.caregiverLabel)
        assertNull(item.caregiverRelationship)
        assertEquals(CaregiverStatus.UNREVIEWED, item.status)
        assertEquals("/files/u-1.jpg", item.snapshotPath)
    }

    @Test
    fun confidenceFormatsAsPercent() {
        assertEquals("72% confidence", UnknownPeopleReviewMapper.confidenceText(0.72f))
        assertEquals("5% confidence", UnknownPeopleReviewMapper.confidenceText(0.05f))
    }

    @Test
    fun confidenceClampsToZeroAndHundredPercent() {
        assertEquals("0% confidence", UnknownPeopleReviewMapper.confidenceText(-0.4f))
        assertEquals("100% confidence", UnknownPeopleReviewMapper.confidenceText(1.5f))
    }

    @Test
    fun createdDateUsesLocaleAwareMonthDayYearPattern() {
        val entity = unknownPerson(
            id = "u-1",
            createdAt = LocalDateTime.of(2026, 1, 10, 18, 30)
        )

        assertEquals(expectedDateText(2026, 1, 10), UnknownPeopleReviewMapper.toItem(entity).createdDateText)
    }

    @Test
    fun statusPassesThroughForEveryStatus() {
        CaregiverStatus.entries.forEach { status ->
            val item = UnknownPeopleReviewMapper.toItem(
                unknownPerson(id = "u-$status", status = status)
            )

            assertEquals(status, item.status)
        }
    }

    @Test
    fun blankLabelFallsBackToUnknownPersonName() {
        val item = UnknownPeopleReviewMapper.toItem(
            unknownPerson(id = "u-1", caregiverLabel = "  ")
        )

        assertEquals("Unknown person", item.displayName)
        assertNull(item.caregiverLabel)
    }

    @Test
    fun nonBlankLabelBecomesDisplayName() {
        val item = UnknownPeopleReviewMapper.toItem(
            unknownPerson(id = "u-1", caregiverLabel = "Nurse Maria")
        )

        assertEquals("Nurse Maria", item.displayName)
        assertEquals("Nurse Maria", item.caregiverLabel)
    }

    @Test
    fun blankSnapshotPathBecomesNull() {
        val item = UnknownPeopleReviewMapper.toItem(
            unknownPerson(id = "u-1", snapshotPath = " ")
        )

        assertNull(item.snapshotPath)
    }

    @Test
    fun presentSnapshotPathIsKept() {
        val item = UnknownPeopleReviewMapper.toItem(
            unknownPerson(id = "u-1", snapshotPath = "/files/u-1.jpg")
        )

        assertEquals("/files/u-1.jpg", item.snapshotPath)
    }

    @Test
    fun mappedItemExposesOnlyDisplaySafeFields() {
        val item = UnknownPeopleReviewMapper.toItem(unknownPerson("u-1"))

        val fieldNames = UnknownPeopleReviewUiState.UnknownPersonItem::class.java
            .declaredFields
            .map { it.name }

        assertFalse(
            "The embedding must never be exposed to the UI",
            fieldNames.contains("faceEmbedding")
        )
        assertTrue(
            fieldNames.containsAll(
                listOf(
                    "id",
                    "displayName",
                    "confidenceText",
                    "createdDateText",
                    "caregiverLabel",
                    "caregiverRelationship",
                    "status",
                    "snapshotPath"
                )
            )
        )
    }

    @Test
    fun mappingIsDeterministic() {
        val entity = unknownPerson(
            id = "u-1",
            createdAt = LocalDateTime.of(2026, 2, 1, 9, 30)
        )

        assertEquals(
            UnknownPeopleReviewMapper.toItem(entity),
            UnknownPeopleReviewMapper.toItem(entity)
        )
    }

    @Test
    fun unreviewedQueueRetainsUnreviewedRows() {
        val entity = unknownPerson("u-1", status = CaregiverStatus.UNREVIEWED)

        val queue = UnknownPeopleReviewMapper.unreviewedQueue(listOf(entity))

        assertEquals(listOf("u-1"), queue.map { it.unknownPersonId })
    }

    @Test
    fun unreviewedQueueExcludesApprovedRows() {
        val entity = unknownPerson("u-1", status = CaregiverStatus.APPROVED)

        val queue = UnknownPeopleReviewMapper.unreviewedQueue(listOf(entity))

        assertTrue(queue.isEmpty())
    }

    @Test
    fun unreviewedQueueExcludesRejectedRows() {
        val entity = unknownPerson("u-1", status = CaregiverStatus.REJECTED)

        val queue = UnknownPeopleReviewMapper.unreviewedQueue(listOf(entity))

        assertTrue(queue.isEmpty())
    }

    @Test
    fun unreviewedQueueOrdersNewestFirst() {
        val newer = unknownPerson(
            id = "u-new",
            createdAt = LocalDateTime.of(2026, 1, 11, 0, 0)
        )
        val older = unknownPerson(
            id = "u-old",
            createdAt = LocalDateTime.of(2026, 1, 9, 0, 0)
        )

        val queue = UnknownPeopleReviewMapper.unreviewedQueue(listOf(older, newer))

        assertEquals(listOf("u-new", "u-old"), queue.map { it.unknownPersonId })
    }

    @Test
    fun unreviewedQueueBreaksTiesByUnknownPersonId() {
        val sameTime = LocalDateTime.of(2026, 1, 10, 0, 0)
        val b = unknownPerson(id = "b", createdAt = sameTime)
        val a = unknownPerson(id = "a", createdAt = sameTime)

        val queue = UnknownPeopleReviewMapper.unreviewedQueue(listOf(b, a))

        assertEquals(listOf("a", "b"), queue.map { it.unknownPersonId })
    }

    @Test
    fun approvedQueueRetainsApprovedRows() {
        val entity = unknownPerson("u-1", status = CaregiverStatus.APPROVED)

        val queue = UnknownPeopleReviewMapper.approvedQueue(listOf(entity))

        assertEquals(listOf("u-1"), queue.map { it.unknownPersonId })
    }

    @Test
    fun approvedQueueExcludesUnreviewedAndRejectedRows() {
        val entities = listOf(
            unknownPerson("u-1", status = CaregiverStatus.UNREVIEWED),
            unknownPerson("u-2", status = CaregiverStatus.REJECTED)
        )

        val queue = UnknownPeopleReviewMapper.approvedQueue(entities)

        assertTrue(queue.isEmpty())
    }

    @Test
    fun approvedQueueOrdersNewestFirstWithDeterministicTies() {
        val sameTime = LocalDateTime.of(2026, 1, 10, 0, 0)
        val b = unknownPerson(id = "b", createdAt = sameTime, status = CaregiverStatus.APPROVED)
        val a = unknownPerson(id = "a", createdAt = sameTime, status = CaregiverStatus.APPROVED)
        val older = unknownPerson(
            id = "older",
            createdAt = LocalDateTime.of(2026, 1, 9, 0, 0),
            status = CaregiverStatus.APPROVED
        )

        val queue = UnknownPeopleReviewMapper.approvedQueue(listOf(b, older, a))

        assertEquals(listOf("a", "b", "older"), queue.map { it.unknownPersonId })
    }

    private fun expectedDateText(year: Int, month: Int, day: Int): String =
        LocalDateTime.of(year, month, day, 18, 30)
            .format(DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.getDefault()))

    private fun unknownPerson(
        id: String,
        createdAt: LocalDateTime = LocalDateTime.of(2026, 1, 10, 12, 0),
        status: CaregiverStatus = CaregiverStatus.UNREVIEWED,
        confidenceScore: Float = 0.72f,
        snapshotPath: String = "/files/$id.jpg",
        caregiverLabel: String? = null,
        caregiverRelationship: String? = null
    ): UnknownPersonEntity = UnknownPersonEntity(
        unknownPersonId = id,
        snapshotPath = snapshotPath,
        faceEmbedding = floatArrayOf(0.1f, 0.2f, 0.3f),
        conversationSummary = null,
        contextKeywords = emptyList(),
        confidenceScore = confidenceScore,
        createdAt = createdAt,
        caregiverStatus = status,
        caregiverLabel = caregiverLabel,
        caregiverRelationship = caregiverRelationship
    )
}
