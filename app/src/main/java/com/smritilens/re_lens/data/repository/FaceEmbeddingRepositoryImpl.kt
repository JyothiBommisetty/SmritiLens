package com.smritilens.re_lens.data.repository

import com.smritilens.re_lens.data.local.dao.FaceEmbeddingDao
import com.smritilens.re_lens.data.local.entity.FaceEmbeddingEntity
import com.smritilens.re_lens.core.model.CaptureAngle
import com.smritilens.re_lens.domain.repository.FaceEmbeddingRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class FaceEmbeddingRepositoryImpl @Inject constructor(
    private val faceEmbeddingDao: FaceEmbeddingDao
) : FaceEmbeddingRepository {

    override fun observeByPersonId(personId: String): Flow<List<FaceEmbeddingEntity>> =
        faceEmbeddingDao.observeByPersonId(personId)

    override suspend fun getAll(): List<FaceEmbeddingEntity> =
        faceEmbeddingDao.getAll()

    override suspend fun getById(embeddingId: String): FaceEmbeddingEntity? =
        faceEmbeddingDao.getById(embeddingId)

    override suspend fun getByPersonAndAngle(
        personId: String,
        captureAngle: CaptureAngle
    ): FaceEmbeddingEntity? = faceEmbeddingDao.getByPersonAndAngle(personId, captureAngle)

    override suspend fun insert(embedding: FaceEmbeddingEntity): Long =
        faceEmbeddingDao.insert(embedding)

    override suspend fun insertAll(embeddings: List<FaceEmbeddingEntity>) =
        faceEmbeddingDao.insertAll(embeddings)

    override suspend fun update(embedding: FaceEmbeddingEntity) =
        faceEmbeddingDao.update(embedding)

    override suspend fun delete(embedding: FaceEmbeddingEntity) =
        faceEmbeddingDao.delete(embedding)

    override suspend fun deleteByPersonId(personId: String) =
        faceEmbeddingDao.deleteByPersonId(personId)
}
