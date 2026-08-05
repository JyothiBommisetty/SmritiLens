package com.smritilens.re_lens.domain.repository

import com.smritilens.re_lens.data.local.entity.QuestionLogEntity
import kotlinx.coroutines.flow.Flow

interface QuestionLogRepository {

    fun observeAll(): Flow<List<QuestionLogEntity>>

    suspend fun getById(questionId: String): QuestionLogEntity?

    suspend fun insert(log: QuestionLogEntity): Long

    suspend fun update(log: QuestionLogEntity)

    suspend fun delete(log: QuestionLogEntity)
}
