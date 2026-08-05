package com.smritilens.re_lens.domain.repository

import com.smritilens.re_lens.data.local.entity.PersonEntity
import kotlinx.coroutines.flow.Flow

interface PersonRepository {

    fun observePeople(): Flow<List<PersonEntity>>

    fun observePerson(personId: String): Flow<PersonEntity?>

    suspend fun getPerson(personId: String): PersonEntity?

    suspend fun insert(person: PersonEntity): Long

    suspend fun update(person: PersonEntity)

    suspend fun delete(person: PersonEntity)
}
