package com.smritilens.re_lens.data.repository

import com.smritilens.re_lens.data.local.dao.UnknownPersonDao
import com.smritilens.re_lens.data.local.entity.UnknownPersonEntity
import com.smritilens.re_lens.domain.repository.UnknownPersonRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class UnknownPersonRepositoryImpl @Inject constructor(
    private val unknownPersonDao: UnknownPersonDao
) : UnknownPersonRepository {

    override fun observeAll(): Flow<List<UnknownPersonEntity>> =
        unknownPersonDao.observeAll()

    override suspend fun getById(unknownPersonId: String): UnknownPersonEntity? =
        unknownPersonDao.getById(unknownPersonId)

    override suspend fun insert(person: UnknownPersonEntity): Long =
        unknownPersonDao.insert(person)

    override suspend fun update(person: UnknownPersonEntity) =
        unknownPersonDao.update(person)

    override suspend fun delete(person: UnknownPersonEntity) =
        unknownPersonDao.delete(person)
}
