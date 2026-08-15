package com.smritilens.re_lens.feature.unknownPeople

import com.smritilens.re_lens.core.model.CaregiverStatus
import com.smritilens.re_lens.core.model.CaptureAngle
import com.smritilens.re_lens.data.local.entity.FaceCaptureEntity
import com.smritilens.re_lens.data.local.entity.FaceEmbeddingEntity
import com.smritilens.re_lens.data.local.entity.PersonEntity
import com.smritilens.re_lens.data.local.entity.PersonWithFaceCount
import com.smritilens.re_lens.data.local.entity.UnknownPersonEntity
import com.smritilens.re_lens.domain.repository.FaceCaptureRepository
import com.smritilens.re_lens.domain.repository.FaceEmbeddingRepository
import com.smritilens.re_lens.domain.repository.PersonRepository
import com.smritilens.re_lens.domain.repository.UnknownPersonRepository
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test

/**
 * Pure-JVM tests for [UnknownPersonPromoter] using hand-rolled recording fakes
 * (no mocking framework, no coroutines-test, no Room) following the project's
 * established test conventions.
 */
class UnknownPersonPromoterTest {

    @Test
    fun promotesApprovedUnknownPersonIntoAllThreeTables() = runBlocking {
        val log = mutableListOf<String>()
        val unknown = FakeUnknownPersonRepository(log).apply { seed(UNKNOWN) }
        val people = FakePersonRepository(log)
        val embeddings = FakeFaceEmbeddingRepository(log)
        val captures = FakeFaceCaptureRepository(log)
        val promoter = promoter(people, embeddings, captures, unknown)

        val outcome = promoter.promote(UNKNOWN_ID)

        assertEquals(PromotionOutcome.Promoted, outcome)
        assertTrue(unknown.deletedIds.contains(UNKNOWN_ID))
        assertEquals(1, people.inserted.size)
        assertEquals(1, embeddings.inserted.size)
        assertEquals(1, captures.inserted.size)
        assertEquals(
            "Writes must happen in order: person, embedding, capture, then unknown delete",
            listOf("person.insert", "embedding.insert", "capture.insert", "unknown.delete"),
            log
        )
        val person = people.inserted.single()
        assertEquals("Nurse Maria", person.name)
        assertEquals("Caregiver", person.relationship)
        assertSame(UNKNOWN.faceEmbedding, embeddings.inserted.single().embedding)
        assertEquals(CaptureAngle.FRONT, embeddings.inserted.single().captureAngle)
        assertEquals(person.personId, embeddings.inserted.single().personId)
        assertEquals(person.personId, captures.inserted.single().personId)
        assertEquals("/files/u-1.jpg", captures.inserted.single().imagePath)
    }

    @Test
    fun missingUnknownPerson_isSilentNoOp() = runBlocking {
        val log = mutableListOf<String>()
        val unknown = FakeUnknownPersonRepository(log)
        val people = FakePersonRepository(log)
        val embeddings = FakeFaceEmbeddingRepository(log)
        val captures = FakeFaceCaptureRepository(log)
        val promoter = promoter(people, embeddings, captures, unknown)

        val outcome = promoter.promote("missing-id")

        assertEquals(PromotionOutcome.NotFound, outcome)
        assertTrue(log.isEmpty())
    }

    @Test
    fun notApprovedUnknownPerson_isSilentNoOp() = runBlocking {
        CaregiverStatus.entries
            .filterNot { it == CaregiverStatus.APPROVED }
            .forEach { status ->
                val log = mutableListOf<String>()
                val unknown = FakeUnknownPersonRepository(log)
                    .apply { seed(UNKNOWN.copy(caregiverStatus = status)) }
                val people = FakePersonRepository(log)
                val embeddings = FakeFaceEmbeddingRepository(log)
                val captures = FakeFaceCaptureRepository(log)
                val promoter = promoter(people, embeddings, captures, unknown)

                val outcome = promoter.promote(UNKNOWN_ID)

                assertEquals(PromotionOutcome.NotEligible, outcome)
                assertTrue(log.isEmpty())
            }
    }

    @Test
    fun duplicateExactName_isSilentNoOp() = runBlocking {
        val log = mutableListOf<String>()
        val unknown = FakeUnknownPersonRepository(log).apply { seed(UNKNOWN) }
        val people = FakePersonRepository(log).apply { seed(person(name = "Nurse Maria")) }
        val embeddings = FakeFaceEmbeddingRepository(log)
        val captures = FakeFaceCaptureRepository(log)
        val promoter = promoter(people, embeddings, captures, unknown)

        val outcome = promoter.promote(UNKNOWN_ID)

        assertEquals(PromotionOutcome.DuplicateName, outcome)
        assertTrue(log.isEmpty())
        assertTrue(unknown.deletedIds.isEmpty())
        assertTrue(people.inserted.isEmpty())
        assertTrue(embeddings.inserted.isEmpty())
        assertTrue(captures.inserted.isEmpty())
    }

    @Test
    fun duplicateCaseInsensitiveName_isSilentNoOp() = runBlocking {
        val log = mutableListOf<String>()
        val unknown = FakeUnknownPersonRepository(log).apply { seed(UNKNOWN) }
        val people = FakePersonRepository(log).apply { seed(person(name = "nurse maria")) }
        val promoter = promoter(people, FakeFaceEmbeddingRepository(log), FakeFaceCaptureRepository(log), unknown)

        val outcome = promoter.promote(UNKNOWN_ID)

        assertEquals(PromotionOutcome.DuplicateName, outcome)
        assertTrue(log.isEmpty())
    }

    @Test
    fun differentExistingName_doesNotBlockPromotion() = runBlocking {
        val unknown = FakeUnknownPersonRepository().apply { seed(UNKNOWN) }
        val people = FakePersonRepository().apply { seed(person(name = "Dr. Rao")) }
        val embeddings = FakeFaceEmbeddingRepository()
        val captures = FakeFaceCaptureRepository()
        val promoter = promoter(people, embeddings, captures, unknown)

        val outcome = promoter.promote(UNKNOWN_ID)

        assertEquals(PromotionOutcome.Promoted, outcome)
        assertEquals(1, people.inserted.size)
        assertTrue(unknown.deletedIds.contains(UNKNOWN_ID))
    }

    @Test
    fun insertFailure_keepsUnknownRowAndEarlierWrites() = runBlocking {
        val log = mutableListOf<String>()
        val unknown = FakeUnknownPersonRepository(log).apply { seed(UNKNOWN) }
        val people = FakePersonRepository(log)
        val embeddings = FakeFaceEmbeddingRepository(log)
        val captures = FakeFaceCaptureRepository(log).apply {
            insertError = IllegalStateException("capture table locked")
        }
        val promoter = promoter(people, embeddings, captures, unknown)

        val exception = assertThrows(IllegalStateException::class.java) {
            runBlocking { promoter.promote(UNKNOWN_ID) }
        }

        assertEquals("capture table locked", exception.message)
        assertTrue(unknown.deletedIds.isEmpty())
        assertEquals(1, people.inserted.size)
        assertEquals(1, embeddings.inserted.size)
        assertEquals(0, captures.inserted.size)
    }

    @Test
    fun unknownDeleteFailure_stillPersistsTargetRowsButPropagates() = runBlocking {
        val unknown = FakeUnknownPersonRepository().apply {
            seed(UNKNOWN)
            deleteError = IllegalStateException("delete failed")
        }
        val people = FakePersonRepository()
        val embeddings = FakeFaceEmbeddingRepository()
        val captures = FakeFaceCaptureRepository()
        val promoter = promoter(people, embeddings, captures, unknown)

        val exception = assertThrows(IllegalStateException::class.java) {
            runBlocking { promoter.promote(UNKNOWN_ID) }
        }

        assertEquals("delete failed", exception.message)
        assertEquals(1, people.inserted.size)
        assertEquals(1, embeddings.inserted.size)
        assertEquals(1, captures.inserted.size)
    }

    private fun promoter(
        people: PersonRepository,
        embeddings: FaceEmbeddingRepository,
        captures: FaceCaptureRepository,
        unknown: UnknownPersonRepository
    ) = UnknownPersonPromoter(
        personRepository = people,
        faceEmbeddingRepository = embeddings,
        faceCaptureRepository = captures,
        unknownPersonRepository = unknown
    )

    // --- recording fakes (no mocking framework) ---

    private class FakeUnknownPersonRepository(
        private val log: MutableList<String>? = null
    ) : UnknownPersonRepository {
        private val store = mutableMapOf<String, UnknownPersonEntity>()
        val deletedIds = mutableListOf<String>()
        var deleteError: Exception? = null

        fun seed(entity: UnknownPersonEntity) {
            store[entity.unknownPersonId] = entity
        }

        override fun observeAll(): Flow<List<UnknownPersonEntity>> = flowOf(store.values.toList())

        override suspend fun getById(unknownPersonId: String): UnknownPersonEntity? =
            store[unknownPersonId]

        override suspend fun insert(person: UnknownPersonEntity): Long {
            store[person.unknownPersonId] = person
            return 1L
        }

        override suspend fun update(person: UnknownPersonEntity) {
            store[person.unknownPersonId] = person
        }

        override suspend fun delete(person: UnknownPersonEntity) {
            log?.add("unknown.delete")
            deleteError?.let { throw it }
            deletedIds += person.unknownPersonId
            store.remove(person.unknownPersonId)
        }
    }

    private class FakePersonRepository(
        private val log: MutableList<String>? = null
    ) : PersonRepository {
        private val store = mutableListOf<PersonEntity>()
        val inserted = mutableListOf<PersonEntity>()

        fun seed(entity: PersonEntity) {
            store += entity
        }

        override fun observePeople(): Flow<List<PersonEntity>> = flowOf(store.toList())

        override fun observePeopleWithFaceCount(): Flow<List<PersonWithFaceCount>> =
            flowOf(emptyList())

        override fun observePerson(personId: String): Flow<PersonEntity?> =
            flowOf(store.firstOrNull { it.personId == personId })

        override suspend fun getPerson(personId: String): PersonEntity? =
            store.firstOrNull { it.personId == personId }

        override suspend fun getPersonByName(name: String): PersonEntity? =
            store.firstOrNull { it.name.equals(name, ignoreCase = true) }

        override suspend fun insert(person: PersonEntity): Long {
            log?.add("person.insert")
            store += person
            inserted += person
            return 1L
        }

        override suspend fun update(person: PersonEntity) = Unit
        override suspend fun delete(person: PersonEntity) = Unit
    }

    private class FakeFaceEmbeddingRepository(
        private val log: MutableList<String>? = null
    ) : FaceEmbeddingRepository {
        val inserted = mutableListOf<FaceEmbeddingEntity>()
        var insertError: Exception? = null

        override fun observeByPersonId(personId: String): Flow<List<FaceEmbeddingEntity>> =
            flowOf(inserted.filter { it.personId == personId })

        override suspend fun getAll(): List<FaceEmbeddingEntity> = inserted.toList()

        override suspend fun getById(embeddingId: String): FaceEmbeddingEntity? =
            inserted.firstOrNull { it.embeddingId == embeddingId }

        override suspend fun getByPersonAndAngle(personId: String, captureAngle: CaptureAngle): FaceEmbeddingEntity? =
            inserted.firstOrNull { it.personId == personId && it.captureAngle == captureAngle }

        override suspend fun insert(embedding: FaceEmbeddingEntity): Long {
            log?.add("embedding.insert")
            insertError?.let { throw it }
            inserted += embedding
            return 1L
        }

        override suspend fun insertAll(embeddings: List<FaceEmbeddingEntity>) = Unit
        override suspend fun update(embedding: FaceEmbeddingEntity) = Unit
        override suspend fun delete(embedding: FaceEmbeddingEntity) = Unit
        override suspend fun deleteByPersonId(personId: String) = Unit
    }

    private class FakeFaceCaptureRepository(
        private val log: MutableList<String>? = null
    ) : FaceCaptureRepository {
        val inserted = mutableListOf<FaceCaptureEntity>()
        var insertError: Exception? = null

        override fun observeByPersonId(personId: String): Flow<List<FaceCaptureEntity>> =
            flowOf(inserted.filter { it.personId == personId })

        override fun observeAllImagePaths(): Flow<List<String>> =
            flowOf(inserted.map { it.imagePath })

        override suspend fun insert(capture: FaceCaptureEntity): Long {
            log?.add("capture.insert")
            insertError?.let { throw it }
            inserted += capture
            return 1L
        }

        override suspend fun deleteByPersonId(personId: String) = Unit
    }

    private companion object {
        const val UNKNOWN_ID = "u-1"

        val UNKNOWN = UnknownPersonEntity(
            unknownPersonId = UNKNOWN_ID,
            snapshotPath = "/files/u-1.jpg",
            faceEmbedding = floatArrayOf(0.1f, 0.2f, 0.3f),
            conversationSummary = null,
            contextKeywords = emptyList(),
            confidenceScore = 0.83f,
            createdAt = LocalDateTime.of(2026, 2, 14, 9, 5),
            caregiverStatus = CaregiverStatus.APPROVED,
            caregiverLabel = "Nurse Maria",
            caregiverRelationship = "Caregiver"
        )

        fun person(name: String) = PersonEntity(
            personId = "existing-$name",
            name = name,
            relationship = "Caregiver",
            notes = null,
            snapshotPath = null,
            highestConfidenceScore = 0.9f,
            isApprovedByCaregiver = true,
            createdAt = LocalDateTime.of(2026, 1, 1, 0, 0),
            updatedAt = LocalDateTime.of(2026, 1, 1, 0, 0)
        )
    }
}
