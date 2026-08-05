package com.smritilens.re_lens.domain.repository

import com.smritilens.re_lens.data.local.entity.MemoryEntity
import kotlinx.coroutines.flow.Flow

interface MemoryRepository {

    fun observeAll(): Flow<List<MemoryEntity>>

    fun observeByPersonId(personId: String): Flow<List<MemoryEntity>>

    suspend fun getById(memoryId: String): MemoryEntity?

    suspend fun insert(memory: MemoryEntity): Long

    suspend fun update(memory: MemoryEntity)

    suspend fun delete(memory: MemoryEntity)
}
