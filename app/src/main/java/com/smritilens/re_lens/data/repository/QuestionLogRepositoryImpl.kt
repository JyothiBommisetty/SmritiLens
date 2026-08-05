package com.smritilens.re_lens.data.repository

import com.smritilens.re_lens.data.local.dao.QuestionLogDao
import com.smritilens.re_lens.data.local.entity.QuestionLogEntity
import com.smritilens.re_lens.domain.repository.QuestionLogRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class QuestionLogRepositoryImpl @Inject constructor(
    private val questionLogDao: QuestionLogDao
) : QuestionLogRepository {

    override fun observeAll(): Flow<List<QuestionLogEntity>> =
        questionLogDao.observeAll()

    override suspend fun getById(questionId: String): QuestionLogEntity? =
        questionLogDao.getById(questionId)

    override suspend fun insert(log: QuestionLogEntity): Long =
        questionLogDao.insert(log)

    override suspend fun update(log: QuestionLogEntity) =
        questionLogDao.update(log)

    override suspend fun delete(log: QuestionLogEntity) =
        questionLogDao.delete(log)
}
