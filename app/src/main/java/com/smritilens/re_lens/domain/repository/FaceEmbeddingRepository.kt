package com.smritilens.re_lens.domain.repository

import com.smritilens.re_lens.data.local.entity.FaceEmbeddingEntity
import com.smritilens.re_lens.core.model.CaptureAngle
import kotlinx.coroutines.flow.Flow

interface FaceEmbeddingRepository {

    fun observeByPersonId(personId: String): Flow<List<FaceEmbeddingEntity>>

    suspend fun getAll(): List<FaceEmbeddingEntity>

    suspend fun getById(embeddingId: String): FaceEmbeddingEntity?

    suspend fun getByPersonAndAngle(
        personId: String,
        captureAngle: CaptureAngle
    ): FaceEmbeddingEntity?

    suspend fun insert(embedding: FaceEmbeddingEntity): Long

    suspend fun insertAll(embeddings: List<FaceEmbeddingEntity>)

    suspend fun update(embedding: FaceEmbeddingEntity)

    suspend fun delete(embedding: FaceEmbeddingEntity)

    suspend fun deleteByPersonId(personId: String)
}
