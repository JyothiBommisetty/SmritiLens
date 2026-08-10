package com.smritilens.re_lens.data.repository

import com.smritilens.re_lens.data.local.dao.PersonDao
import com.smritilens.re_lens.data.local.entity.PersonEntity
import com.smritilens.re_lens.data.local.entity.PersonWithFaceCount
import com.smritilens.re_lens.domain.repository.PersonRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class PersonRepositoryImpl @Inject constructor(
    private val personDao: PersonDao
) : PersonRepository {

    override fun observePeople(): Flow<List<PersonEntity>> = personDao.observeAll()

    override fun observePeopleWithFaceCount(): Flow<List<PersonWithFaceCount>> =
        personDao.observeAllWithFaceCount()

    override fun observePerson(personId: String): Flow<PersonEntity?> =
        personDao.observeById(personId)

    override suspend fun getPerson(personId: String): PersonEntity? =
        personDao.getById(personId)

    override suspend fun getPersonByName(name: String): PersonEntity? =
        personDao.getByName(name)

    override suspend fun insert(person: PersonEntity): Long = personDao.insert(person)

    override suspend fun update(person: PersonEntity) = personDao.update(person)

    override suspend fun delete(person: PersonEntity) = personDao.delete(person)
}
