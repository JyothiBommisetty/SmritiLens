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

class RecognitionEngineImplTest {

    private val threshold = 0.75f

    private fun engine(
        gallery: List<FaceEmbeddingEntity>,
        people: List<PersonEntity>
    ): RecognitionEngineImpl = RecognitionEngineImpl(
        faceEmbeddingEngine = FakeEmbeddingEngine(),
        embeddingComparator = CosineSimilarityComparator(),
        personRepository = FakePersonRepository(people),
        faceEmbeddingRepository = FakeEmbeddingRepository(gallery)
    )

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
    fun perfectMatch_returnsKnown() = runBlocking {
        val result = engine(
            gallery = listOf(embedding("1", "a", 1f, 0f, 0f)),
            people = listOf(person("a", "Ava"))
        ).match(query(1f, 0f, 0f), threshold)

        assertEquals(RecognitionResultKind.KNOWN, result.kind)
        assertEquals("a", result.bestMatch?.personId)
        assertEquals("Ava", result.bestMatch?.personName)
        assertEquals(1.0f, result.bestMatch?.similarityScore!!, 1e-6f)
        assertTrue(result.inferenceTimeMillis >= 0L)
    }

    @Test
    fun unknownFace_returnsUnknownWithRankedCandidates() = runBlocking {
        val result = engine(
            gallery = listOf(embedding("1", "a", 1f, 0f, 0f)),
            people = listOf(person("a", "Ava"))
        ).match(query(0f, 1f, 0f), threshold)

        assertEquals(RecognitionResultKind.UNKNOWN, result.kind)
        assertNull(result.bestMatch)
        assertEquals(1, result.candidates.size)
        assertEquals("a", result.candidates[0].personId)
        assertEquals(0.0f, result.candidates[0].similarityScore, 1e-6f)
    }

    @Test
    fun thresholdBoundary_isInclusive() = runBlocking {
        // query=[1,0]; stored at exactly cos = 0.75 -> KNOWN at threshold 0.75.
        val onBoundary = engine(
            gallery = listOf(embedding("1", "a", 0.75f, kotlin.math.sqrt(0.4375f))),
            people = listOf(person("a", "Ava"))
        ).match(query(1f, 0f), threshold)

        assertEquals(RecognitionResultKind.KNOWN, onBoundary.kind)
        assertEquals(0.75f, onBoundary.bestMatch?.similarityScore!!, 1e-5f)

        // Just below threshold (cos = 1/sqrt(2) ~ 0.707) -> UNKNOWN.
        val justBelow = engine(
            gallery = listOf(embedding("1", "a", 0.5f, 0.5f)),
            people = listOf(person("a", "Ava"))
        ).match(query(1f, 0f), threshold)

        assertEquals(RecognitionResultKind.UNKNOWN, justBelow.kind)
    }

    @Test
    fun multipleEmbeddingsPerPerson_keepsBestScoreOnce() = runBlocking {
        // Person "a" has a perfect (1.0) and a mediocre (0.0) embedding.
        // Person "b" has a 0.8 embedding.
        val result = engine(
            gallery = listOf(
                embedding("1", "a", 1f, 0f, 0f),
                embedding("2", "a", 0f, 1f, 0f),
                embedding("3", "b", 0.8f, 0.6f, 0f)
            ),
            people = listOf(person("a", "Ava"), person("b", "Ben"))
        ).match(query(1f, 0f, 0f), threshold)

        assertEquals(RecognitionResultKind.KNOWN, result.kind)
        assertEquals(2, result.candidates.size)
        // "a" appears once, with its best score (1.0), ranked first.
        assertEquals("a", result.candidates[0].personId)
        assertEquals(1.0f, result.candidates[0].similarityScore, 1e-6f)
        assertEquals("b", result.candidates[1].personId)
        assertEquals(0.8f, result.candidates[1].similarityScore, 1e-6f)
        assertEquals("a", result.bestMatch?.personId)
    }

    @Test
    fun multiplePeople_topFiveRankedDescending() = runBlocking {
        // Six people with distinct scores: a 1.0, b 0.95, c 0.9, d 0.85,
        // e 0.8, f 0.7. Top 5 are a..e; f is excluded.
        val gallery = listOf(
            embedding("1", "a", 1f, 0f, 0f),
            embedding("2", "b", 0.95f, 0.312f, 0f),
            embedding("3", "c", 0.9f, 0.435f, 0f),
            embedding("4", "d", 0.85f, 0.526f, 0f),
            embedding("5", "e", 0.8f, 0.6f, 0f),
            embedding("6", "f", 0.7f, 0.714f, 0f)
        )
        val people = listOf(
            person("a", "Ava"), person("b", "Ben"), person("c", "Cid"),
            person("d", "Dev"), person("e", "Eli"), person("f", "Fin")
        )

        val result = engine(gallery, people).match(query(1f, 0f, 0f), threshold)

        assertEquals(RecognitionResultKind.KNOWN, result.kind)
        assertEquals(5, result.candidates.size)
        assertEquals(
            listOf("a", "b", "c", "d", "e"),
            result.candidates.map { it.personId }
        )
        assertTrue(
            result.candidates.zipWithNext().all { (first, second) ->
                first.similarityScore >= second.similarityScore
            }
        )
        assertTrue(result.candidates.map { it.personId }.none { it == "f" })
        assertEquals("a", result.bestMatch?.personId)
    }

    @Test
    fun emptyDatabase_returnsUnknownWithNoCandidates() = runBlocking {
        val result = engine(gallery = emptyList(), people = listOf(person("a", "Ava")))
            .match(query(1f, 0f, 0f), threshold)

        assertEquals(RecognitionResultKind.UNKNOWN, result.kind)
        assertNull(result.bestMatch)
        assertTrue(result.candidates.isEmpty())
    }

    @Test
    fun corruptEmbedding_isSkippedWithoutFailingRecognition() = runBlocking {
        // Person "b" has NaN and wrong-size embeddings (corrupt); person "c"
        // has a zero-vector embedding. They must be skipped; "a" still matches.
        val result = engine(
            gallery = listOf(
                embedding("1", "a", 1f, 0f, 0f),
                embedding("2", "b", Float.NaN, 0f, 0f),
                embedding("3", "b", 0f, 0f),
                embedding("4", "c", 0f, 0f, 0f)
            ),
            people = listOf(person("a", "Ava"), person("b", "Ben"), person("c", "Cid"))
        ).match(query(1f, 0f, 0f), threshold)

        assertEquals(RecognitionResultKind.KNOWN, result.kind)
        assertEquals("a", result.bestMatch?.personId)
        assertTrue(result.candidates.none { it.personId == "b" })
        assertTrue(result.candidates.none { it.personId == "c" })
    }

    private class FakeEmbeddingEngine : FaceEmbeddingEngine {
        override suspend fun embed(alignedFace: AlignedFaceImage): FaceEmbeddingResult =
            error("Not used by match-level unit tests.")
    }

    private class FakeEmbeddingRepository(
        var gallery: List<FaceEmbeddingEntity>
    ) : FaceEmbeddingRepository {
        override suspend fun getAll(): List<FaceEmbeddingEntity> = gallery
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
        val people: List<PersonEntity>
    ) : PersonRepository {
        override fun observePeople(): Flow<List<PersonEntity>> = flowOf(people)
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
