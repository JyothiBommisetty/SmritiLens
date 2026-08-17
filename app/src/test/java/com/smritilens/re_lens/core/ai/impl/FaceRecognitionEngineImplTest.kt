package com.smritilens.re_lens.core.ai.impl

import com.smritilens.re_lens.core.ai.contracts.FaceEmbeddingEngine
import com.smritilens.re_lens.core.ai.models.FaceEmbeddingResult
import com.smritilens.re_lens.core.common.OperationResult
import com.smritilens.re_lens.core.model.CaptureAngle
import com.smritilens.re_lens.data.local.entity.FaceEmbeddingEntity
import com.smritilens.re_lens.data.local.entity.PersonEntity
import com.smritilens.re_lens.data.local.entity.PersonWithFaceCount
import com.smritilens.re_lens.data.local.entity.UnknownPersonEntity
import com.smritilens.re_lens.domain.repository.FaceEmbeddingRepository
import com.smritilens.re_lens.domain.repository.PersonRepository
import com.smritilens.re_lens.domain.repository.UnknownPersonRepository
import java.time.Instant
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class FaceRecognitionEngineImplTest {

    private lateinit var embeddingEngine: FakeEmbeddingEngine
    private lateinit var embeddingRepository: FakeEmbeddingRepository
    private lateinit var personRepository: FakePersonRepository
    private lateinit var unknownPersonRepository: FakeUnknownPersonRepository
    private lateinit var engine: FaceRecognitionEngineImpl

    private val queryEmbedding = floatArrayOf(1f, 0f, 0f, 0f)
    private val enrolledEmbedding = floatArrayOf(1f, 0f, 0f, 0f)

    @Before
    fun setUp() {
        embeddingEngine = FakeEmbeddingEngine(queryEmbedding)
        embeddingRepository = FakeEmbeddingRepository()
        personRepository = FakePersonRepository()
        unknownPersonRepository = FakeUnknownPersonRepository()
        engine = FaceRecognitionEngineImpl(
            faceEmbeddingEngine = embeddingEngine,
            faceEmbeddingRepository = embeddingRepository,
            personRepository = personRepository,
            unknownPersonRepository = unknownPersonRepository,
            matchThreshold = 0.5f
        )
    }

    @Test
    fun `recognize updates highestConfidenceScore on match`() = runBlocking {
        val person = makePerson("p-1", "Alice", highestConfidenceScore = null)
        personRepository.insert(person)
        embeddingRepository.insert(
            makeEmbedding("p-1", CaptureAngle.FRONT, enrolledEmbedding)
        )

        val result = engine.recognize("snapshot.jpg")
        assertTrue(result is OperationResult.Success)

        val updated = personRepository.getPerson("p-1")
        assertEquals(1f, updated!!.highestConfidenceScore!!, 1e-6f)
    }

    @Test
    fun `recognize does not lower existing higher score`() = runBlocking {
        val person = makePerson("p-1", "Alice", highestConfidenceScore = 0.99f)
        personRepository.insert(person)
        val partialMatchEmbedding = floatArrayOf(0.8f, 0.6f, 0f, 0f)
        embeddingRepository.insert(
            makeEmbedding("p-1", CaptureAngle.FRONT, partialMatchEmbedding)
        )

        val result = engine.recognize("snapshot.jpg")
        assertTrue(result is OperationResult.Success)

        val updated = personRepository.getPerson("p-1")
        assertEquals(0.99f, updated!!.highestConfidenceScore!!, 1e-6f)
    }

    @Test
    fun `recognize does not update score on unknown person`() = runBlocking {
        val person = makePerson("p-1", "Alice", highestConfidenceScore = null)
        personRepository.insert(person)
        embeddingRepository.insert(
            makeEmbedding("p-1", CaptureAngle.FRONT, floatArrayOf(0f, 1f, 0f, 0f))
        )

        val result = engine.recognize("snapshot.jpg")
        assertTrue(result is OperationResult.Success)

        val updated = personRepository.getPerson("p-1")
        assertNull(updated!!.highestConfidenceScore)
    }

    @Test
    fun `recognize persists unknown person when no match`() = runBlocking {
        val result = engine.recognize("snapshot.jpg")
        assertTrue(result is OperationResult.Success)
        assertEquals(1, unknownPersonRepository.inserted.size)
        assertEquals("snapshot.jpg", unknownPersonRepository.inserted[0].snapshotPath)
    }

    private fun makePerson(
        id: String,
        name: String,
        highestConfidenceScore: Float?
    ) = PersonEntity(
        personId = id,
        name = name,
        relationship = "Family",
        notes = null,
        snapshotPath = null,
        highestConfidenceScore = highestConfidenceScore,
        isApprovedByCaregiver = false,
        createdAt = LocalDateTime.now(),
        updatedAt = LocalDateTime.now()
    )

    private fun makeEmbedding(
        personId: String,
        angle: CaptureAngle,
        embedding: FloatArray
    ) = FaceEmbeddingEntity(
        embeddingId = "${personId}_${angle.name}",
        personId = personId,
        embedding = embedding,
        captureAngle = angle,
        createdAt = LocalDateTime.now()
    )

    private class FakeEmbeddingEngine(
        private val embedding: FloatArray
    ) : FaceEmbeddingEngine {
        override suspend fun generateEmbedding(
            snapshotPath: String
        ): OperationResult<FaceEmbeddingResult> =
            OperationResult.Success(
                FaceEmbeddingResult(
                    snapshotPath = snapshotPath,
                    embedding = embedding,
                    modelName = "test",
                    embeddingDimension = embedding.size,
                    generatedAt = Instant.now()
                )
            )
    }

    private class FakeEmbeddingRepository : FaceEmbeddingRepository {
        private val stored = mutableListOf<FaceEmbeddingEntity>()
        override suspend fun insert(embedding: FaceEmbeddingEntity): Long {
            stored.add(embedding)
            return 1
        }
        override suspend fun insertAll(embeddings: List<FaceEmbeddingEntity>) {
            stored.addAll(embeddings)
        }
        override suspend fun getAll(): List<FaceEmbeddingEntity> = stored.toList()
        override suspend fun getById(embeddingId: String) =
            stored.firstOrNull { it.embeddingId == embeddingId }
        override suspend fun getByPersonAndAngle(
            personId: String, captureAngle: CaptureAngle
        ): FaceEmbeddingEntity? =
            stored.firstOrNull { it.personId == personId && it.captureAngle == captureAngle }
        override fun observeByPersonId(personId: String) =
            kotlinx.coroutines.flow.flowOf(stored.filter { it.personId == personId })
        override suspend fun update(embedding: FaceEmbeddingEntity) {}
        override suspend fun delete(embedding: FaceEmbeddingEntity) {}
        override suspend fun deleteByPersonId(personId: String) {
            stored.removeAll { it.personId == personId }
        }
    }

    private class FakePersonRepository : PersonRepository {
        private val stored = mutableMapOf<String, PersonEntity>()
        override fun observePeople() =
            kotlinx.coroutines.flow.flowOf(stored.values.toList())
        override fun observePeopleWithFaceCount() =
            kotlinx.coroutines.flow.flowOf(emptyList<PersonWithFaceCount>())
        override fun observePerson(personId: String) =
            kotlinx.coroutines.flow.flowOf(stored[personId])
        override suspend fun getPerson(personId: String) = stored[personId]
        override suspend fun getPersonByName(name: String) =
            stored.values.firstOrNull { it.name.equals(name, ignoreCase = true) }
        override suspend fun insert(person: PersonEntity): Long {
            stored[person.personId] = person
            return 1
        }
        override suspend fun update(person: PersonEntity) {
            stored[person.personId] = person
        }
        override suspend fun delete(person: PersonEntity) {
            stored.remove(person.personId)
        }
    }

    private class FakeUnknownPersonRepository : UnknownPersonRepository {
        val inserted = mutableListOf<UnknownPersonEntity>()
        override suspend fun insert(person: UnknownPersonEntity): Long {
            inserted.add(person)
            return 1
        }
        override suspend fun getById(unknownPersonId: String) = inserted.firstOrNull { it.unknownPersonId == unknownPersonId }
        override suspend fun update(person: UnknownPersonEntity) {}
        override suspend fun delete(person: UnknownPersonEntity) {}
        override fun observeAll() = kotlinx.coroutines.flow.flowOf(inserted.toList())
    }
}
