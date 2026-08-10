package com.smritilens.re_lens.domain.repository

import com.smritilens.re_lens.data.local.entity.PersonEntity
import com.smritilens.re_lens.data.local.entity.PersonWithFaceCount
import kotlinx.coroutines.flow.Flow

interface PersonRepository {

    fun observePeople(): Flow<List<PersonEntity>>

    fun observePeopleWithFaceCount(): Flow<List<PersonWithFaceCount>>

    fun observePerson(personId: String): Flow<PersonEntity?>

    suspend fun getPerson(personId: String): PersonEntity?

    /** Case-insensitive name lookup used to guard against duplicate people. */
    suspend fun getPersonByName(name: String): PersonEntity?

    suspend fun insert(person: PersonEntity): Long

    suspend fun update(person: PersonEntity)

    suspend fun delete(person: PersonEntity)
}
