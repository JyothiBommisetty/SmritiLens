package com.smritilens.re_lens.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.smritilens.re_lens.data.local.entity.QuestionLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuestionLogDao {

    @Insert
    suspend fun insert(log: QuestionLogEntity): Long

    @Update
    suspend fun update(log: QuestionLogEntity)

    @Delete
    suspend fun delete(log: QuestionLogEntity)

    @Query("SELECT * FROM question_logs ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<QuestionLogEntity>>

    @Query("SELECT * FROM question_logs WHERE questionId = :questionId")
    suspend fun getById(questionId: String): QuestionLogEntity?
}
