package com.smritilens.re_lens.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.smritilens.re_lens.data.local.entity.FaceCaptureEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FaceCaptureDao {

    @Insert
    suspend fun insert(capture: FaceCaptureEntity): Long

    @Query("SELECT * FROM face_captures WHERE personId = :personId ORDER BY createdAt ASC")
    fun observeByPersonId(personId: String): Flow<List<FaceCaptureEntity>>

    @Query("DELETE FROM face_captures WHERE personId = :personId")
    suspend fun deleteByPersonId(personId: String)
}
