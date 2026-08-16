package com.smritilens.re_lens.core.vision

import com.smritilens.re_lens.core.model.CaptureAngle
import com.smritilens.re_lens.core.vision.model.AlignedFaceImage
import com.smritilens.re_lens.core.vision.model.FaceEmbedding
import com.smritilens.re_lens.core.vision.model.FaceEmbeddingResult
import com.smritilens.re_lens.core.vision.model.RecognitionResultKind
import com.smritilens.re_lens.data.local.entity.FaceEmbeddingEntity
import com.smritilens.re_lens.data.local.entity.PersonEntity
import com.smritilens.re_lens.data.local.entity.PersonWithFaceCount
import com.smritilens.re_lens.domain.repository.FaceEmbeddingRepository
import com.smritilens.re_lens.domain.repository.PersonRepository
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sun.misc.Unsafe

/**
 * Pure-JVM tests for the [RecognitionEngineImpl] error paths: embedding
 * failure propagation (a missing model surfaces as
 * [RecognitionException.Type.EMBEDDING_FAILED]), unusable query embeddings,
 * and gallery / people load failures. Every failure must yield a typed
 * [RecognitionResultKind.ERROR] result with no fabricated candidate or match.
 */
class RecognitionEngineImplErrorTest {

    private val threshold = 0.75f

    /**
     * The engine's public entry point takes an [AlignedFaceImage], but its
     * constructor runs Kotlin non-null checks, and the bitmap fields cannot be
     * produced on a plain JVM. The fakes never read the bitmap — the fixed one
     * returns a constant embedding and the failing one throws first — so an
     * instance is allocated without running the constructor.
     */
    private fun alignedFace(): AlignedFaceImage {
        val unsafeField = Unsafe::class.java.getDeclaredField("theUnsafe")
        unsafeField.isAccessible = true
        val unsafe = unsafeField.get(null) as Unsafe
        return unsafe.allocateInstance(AlignedFaceImage::class.java) as AlignedFaceImage
    }

    private fun query(vararg values: Float) = FaceEmbedding(
        embedding = floatArrayOf(*values),
        vectorSize = values.size,
        inferenceTimeMillis = 0L,
        modelVersion = "1.0"
    )

    private fun embedding(id: String, personId: String, vararg values: Float) =
        FaceEmbeddingEntity(
            embeddingId = id,
            personId = personId,
            embedding = floatArrayOf(*values),
            captureAngle = CaptureAngle.FRONT,
            createdAt = LocalDateTime.now()
        )

    private fun person(id: String, name: String) = PersonEntity(
        personId = id,
        name = name,
        relationship = "family",
        notes = null,
        snapshotPath = null,
        highestConfidenceScore = null,
        isApprovedByCaregiver = true,
        createdAt = LocalDateTime.now(),
        updatedAt = LocalDateTime.now()
    )

    @Test
    fun missingModel_propagatesAsEmbeddingFailedError() = runBlocking {
        val engine = RecognitionEngineImpl(
            faceEmbeddingEngine = FailingEmbeddingEngine(
                FaceEmbeddingException(FaceEmbeddingException.Type.MODEL_NOT_AVAILABLE)
            ),
            embeddingComparator = CosineSimilarityComparator(),
            personRepository = FakePersonRepository(listOf(person("a", "Ava"))),
            faceEmbeddingRepository = FakeEmbeddingRepository(
                listOf(embedding("1", "a", 1f, 0f, 0f))
            )
        )

        val result = engine.recognize(alignedFace(), threshold)

        assertEquals(RecognitionResultKind.ERROR, result.kind)
        assertNull(result.bestMatch)
        assertTrue(result.candidates.isEmpty())
        assertEquals(threshold, result.thresholdUsed)
        assertEquals(
            RecognitionException.Type.EMBEDDING_FAILED,
            result.cause?.type
        )
        assertTrue(
            "The FaceEmbeddingException must be preserved as the cause",
            result.cause?.cause is FaceEmbeddingException
        )
        assertEquals(
            FaceEmbeddingException.Type.MODEL_NOT_AVAILABLE,
            (result.cause?.cause as FaceEmbeddingException).type
        )
    }

    @Test
    fun emptyQuery_returnsUnusableQueryError() = runBlocking {
        val result = engine(gallery = emptyList()).match(query(), threshold)

        assertEquals(RecognitionResultKind.ERROR, result.kind)
        assertEquals(
            RecognitionException.Type.UNUSABLE_QUERY,
            result.cause?.type
        )
        assertNull(result.bestMatch)
    }

    @Test
    fun nonFiniteQuery_returnsUnusableQueryError() = runBlocking {
        val result = engine(gallery = emptyList())
            .match(query(Float.NaN, 0f), threshold)

        assertEquals(RecognitionResultKind.ERROR, result.kind)
        assertEquals(
            RecognitionException.Type.UNUSABLE_QUERY,
            result.cause?.type
        )
    }

    @Test
    fun zeroMagnitudeQuery_returnsUnusableQueryError() = runBlocking {
        val result = engine(gallery = emptyList()).match(query(0f, 0f), threshold)

        assertEquals(RecognitionResultKind.ERROR, result.kind)
        assertEquals(
            RecognitionException.Type.UNUSABLE_QUERY,
            result.cause?.type
        )
    }

    @Test
    fun galleryLoadFailure_returnsGalleryLoadFailedError() = runBlocking {
        val engine = RecognitionEngineImpl(
            faceEmbeddingEngine = FixedEmbeddingEngine(query(1f, 0f, 0f)),
            embeddingComparator = CosineSimilarityComparator(),
            personRepository = FakePersonRepository(listOf(person("a", "Ava"))),
            faceEmbeddingRepository = FakeEmbeddingRepository(
                gallery = emptyList(),
                failOnGetAll = true
            )
        )

        val result = engine.recognize(alignedFace(), threshold)

        assertEquals(RecognitionResultKind.ERROR, result.kind)
        assertEquals(
            RecognitionException.Type.GALLERY_LOAD_FAILED,
            result.cause?.type
        )
        assertNull(result.bestMatch)
        assertTrue(result.candidates.isEmpty())
    }

    @Test
    fun peopleLoadFailure_returnsPeopleLoadFailedError() = runBlocking {
        val engine = RecognitionEngineImpl(
            faceEmbeddingEngine = FixedEmbeddingEngine(query(1f, 0f, 0f)),
            embeddingComparator = CosineSimilarityComparator(),
            personRepository = FakePersonRepository(
                people = listOf(person("a", "Ava")),
                failOnObserve = true
            ),
            faceEmbeddingRepository = FakeEmbeddingRepository(
                listOf(embedding("1", "a", 1f, 0f, 0f))
            )
        )

        val result = engine.recognize(alignedFace(), threshold)

        assertEquals(RecognitionResultKind.ERROR, result.kind)
        assertEquals(
            RecognitionException.Type.PEOPLE_LOAD_FAILED,
            result.cause?.type
        )
        assertNull(result.bestMatch)
        assertTrue(result.candidates.isEmpty())
    }

    private fun engine(
        gallery: List<FaceEmbeddingEntity>
    ): RecognitionEngineImpl = RecognitionEngineImpl(
        faceEmbeddingEngine = FixedEmbeddingEngine(query(1f, 0f, 0f)),
        embeddingComparator = CosineSimilarityComparator(),
        personRepository = FakePersonRepository(listOf(person("a", "Ava"))),
        faceEmbeddingRepository = FakeEmbeddingRepository(gallery)
    )

    private class FixedEmbeddingEngine(
        private val embedding: FaceEmbedding
    ) : FaceEmbeddingEngine {
        override suspend fun embed(alignedFace: AlignedFaceImage): FaceEmbeddingResult =
            FaceEmbeddingResult(embedding = embedding, modelInputSize = 160)
    }

    private class FailingEmbeddingEngine(
        private val failure: FaceEmbeddingException
    ) : FaceEmbeddingEngine {
        override suspend fun embed(alignedFace: AlignedFaceImage): FaceEmbeddingResult =
            throw failure
    }

    private class FakeEmbeddingRepository(
        var gallery: List<FaceEmbeddingEntity>,
        private val failOnGetAll: Boolean = false
    ) : FaceEmbeddingRepository {
        override suspend fun getAll(): List<FaceEmbeddingEntity> {
            if (failOnGetAll) error("simulated gallery load failure")
            return gallery
        }
        override fun observeByPersonId(personId: String): Flow<List<FaceEmbeddingEntity>> =
            error("Not used.")
        override suspend fun getById(embeddingId: String): FaceEmbeddingEntity? =
            error("Not used.")
        override suspend fun getByPersonAndAngle(
            personId: String,
            captureAngle: CaptureAngle
        ): FaceEmbeddingEntity? = error("Not used.")
        override suspend fun insert(embedding: FaceEmbeddingEntity): Long = error("Not used.")
        override suspend fun insertAll(embeddings: List<FaceEmbeddingEntity>) = error("Not used.")
        override suspend fun update(embedding: FaceEmbeddingEntity) = error("Not used.")
        override suspend fun delete(embedding: FaceEmbeddingEntity) = error("Not used.")
        override suspend fun deleteByPersonId(personId: String) = error("Not used.")
    }

    private class FakePersonRepository(
        val people: List<PersonEntity>,
        private val failOnObserve: Boolean = false
    ) : PersonRepository {
        override fun observePeople(): Flow<List<PersonEntity>> {
            if (failOnObserve) throw IllegalStateException("simulated people load failure")
            return flowOf(people)
        }
        override fun observePeopleWithFaceCount(): Flow<List<PersonWithFaceCount>> =
            error("Not used.")
        override fun observePerson(personId: String): Flow<PersonEntity?> = error("Not used.")
        override suspend fun getPerson(personId: String): PersonEntity? = error("Not used.")
        override suspend fun getPersonByName(name: String): PersonEntity? = error("Not used.")
        override suspend fun insert(person: PersonEntity): Long = error("Not used.")
        override suspend fun update(person: PersonEntity) = error("Not used.")
        override suspend fun delete(person: PersonEntity) = error("Not used.")
    }
}
