package com.smritilens.re_lens.domain.repository

import com.smritilens.re_lens.data.local.entity.UnknownPersonEntity
import kotlinx.coroutines.flow.Flow

interface UnknownPersonRepository {

    fun observeAll(): Flow<List<UnknownPersonEntity>>

    suspend fun getById(unknownPersonId: String): UnknownPersonEntity?

    suspend fun insert(person: UnknownPersonEntity): Long

    suspend fun update(person: UnknownPersonEntity)

    suspend fun delete(person: UnknownPersonEntity)
}
