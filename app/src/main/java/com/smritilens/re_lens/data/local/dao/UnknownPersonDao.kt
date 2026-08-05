package com.smritilens.re_lens.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.smritilens.re_lens.data.local.entity.UnknownPersonEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UnknownPersonDao {

    @Insert
    suspend fun insert(person: UnknownPersonEntity): Long

    @Update
    suspend fun update(person: UnknownPersonEntity)

    @Delete
    suspend fun delete(person: UnknownPersonEntity)

    @Query("SELECT * FROM unknown_people ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<UnknownPersonEntity>>

    @Query("SELECT * FROM unknown_people WHERE unknownPersonId = :unknownPersonId")
    suspend fun getById(unknownPersonId: String): UnknownPersonEntity?
}
