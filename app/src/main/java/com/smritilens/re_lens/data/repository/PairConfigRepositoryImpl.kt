package com.smritilens.re_lens.data.repository

import com.smritilens.re_lens.data.local.dao.PairConfigDao
import com.smritilens.re_lens.data.local.entity.PairConfigEntity
import com.smritilens.re_lens.domain.repository.PairConfigRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class PairConfigRepositoryImpl @Inject constructor(
    private val pairConfigDao: PairConfigDao
) : PairConfigRepository {

    override fun observeLatest(): Flow<PairConfigEntity?> =
        pairConfigDao.observeLatest()

    override suspend fun getById(pairToken: String): PairConfigEntity? =
        pairConfigDao.getById(pairToken)

    override suspend fun insert(config: PairConfigEntity): Long =
        pairConfigDao.insert(config)

    override suspend fun update(config: PairConfigEntity) =
        pairConfigDao.update(config)

    override suspend fun delete(config: PairConfigEntity) =
        pairConfigDao.delete(config)
}
