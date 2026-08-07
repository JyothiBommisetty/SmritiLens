package com.smritilens.re_lens.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.smritilens.re_lens.core.model.CaptureAngle
import com.smritilens.re_lens.data.local.entity.FaceEmbeddingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FaceEmbeddingDao {

    @Insert
    suspend fun insert(embedding: FaceEmbeddingEntity): Long

    @Insert
    suspend fun insertAll(embeddings: List<FaceEmbeddingEntity>)

    @Update
    suspend fun update(embedding: FaceEmbeddingEntity)

    @Delete
    suspend fun delete(embedding: FaceEmbeddingEntity)

    @Query("SELECT * FROM face_embeddings WHERE personId = :personId ORDER BY createdAt ASC")
    fun observeByPersonId(personId: String): Flow<List<FaceEmbeddingEntity>>

    @Query("SELECT * FROM face_embeddings")
    suspend fun getAll(): List<FaceEmbeddingEntity>

    @Query("DELETE FROM face_embeddings WHERE personId = :personId")
    suspend fun deleteByPersonId(personId: String)

    @Query("SELECT * FROM face_embeddings WHERE embeddingId = :embeddingId")
    suspend fun getById(embeddingId: String): FaceEmbeddingEntity?

    @Query(
        "SELECT * FROM face_embeddings WHERE personId = :personId " +
            "AND captureAngle = :captureAngle LIMIT 1"
    )
    suspend fun getByPersonAndAngle(
        personId: String,
        captureAngle: CaptureAngle
    ): FaceEmbeddingEntity?
}
