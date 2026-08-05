package com.smritilens.re_lens.domain.repository

import com.smritilens.re_lens.data.local.entity.PairConfigEntity
import kotlinx.coroutines.flow.Flow

interface PairConfigRepository {

    fun observeLatest(): Flow<PairConfigEntity?>

    suspend fun getById(pairToken: String): PairConfigEntity?

    suspend fun insert(config: PairConfigEntity): Long

    suspend fun update(config: PairConfigEntity)

    suspend fun delete(config: PairConfigEntity)
}
