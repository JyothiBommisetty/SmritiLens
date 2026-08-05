package com.smritilens.re_lens.data.repository

import com.smritilens.re_lens.data.local.dao.ReminderDao
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import com.smritilens.re_lens.domain.repository.ReminderRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class ReminderRepositoryImpl @Inject constructor(
    private val reminderDao: ReminderDao
) : ReminderRepository {

    override fun observeAll(): Flow<List<ReminderEntity>> = reminderDao.observeAll()

    override suspend fun getById(reminderId: String): ReminderEntity? =
        reminderDao.getById(reminderId)

    override suspend fun insert(reminder: ReminderEntity): Long = reminderDao.insert(reminder)

    override suspend fun update(reminder: ReminderEntity) = reminderDao.update(reminder)

    override suspend fun delete(reminder: ReminderEntity) = reminderDao.delete(reminder)
}
