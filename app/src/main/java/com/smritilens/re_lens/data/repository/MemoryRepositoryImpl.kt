package com.smritilens.re_lens.data.repository

import com.smritilens.re_lens.data.local.dao.MemoryDao
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import com.smritilens.re_lens.domain.repository.MemoryRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class MemoryRepositoryImpl @Inject constructor(
    private val memoryDao: MemoryDao
) : MemoryRepository {

    override fun observeAll(): Flow<List<MemoryEntity>> = memoryDao.observeAll()

    override fun observeByPersonId(personId: String): Flow<List<MemoryEntity>> =
        memoryDao.observeByPersonId(personId)

    override suspend fun getById(memoryId: String): MemoryEntity? =
        memoryDao.getById(memoryId)

    override suspend fun insert(memory: MemoryEntity): Long = memoryDao.insert(memory)

    override suspend fun update(memory: MemoryEntity) = memoryDao.update(memory)

    override suspend fun delete(memory: MemoryEntity) = memoryDao.delete(memory)
}
