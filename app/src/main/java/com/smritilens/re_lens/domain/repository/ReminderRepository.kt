package com.smritilens.re_lens.domain.repository

import com.smritilens.re_lens.data.local.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

interface ReminderRepository {

    fun observeAll(): Flow<List<ReminderEntity>>

    suspend fun getById(reminderId: String): ReminderEntity?

    suspend fun insert(reminder: ReminderEntity): Long

    suspend fun update(reminder: ReminderEntity)

    suspend fun delete(reminder: ReminderEntity)
}
