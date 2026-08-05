package com.smritilens.re_lens.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.smritilens.re_lens.data.local.entity.MemoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {

    @Insert
    suspend fun insert(memory: MemoryEntity): Long

    @Update
    suspend fun update(memory: MemoryEntity)

    @Delete
    suspend fun delete(memory: MemoryEntity)

    @Query("SELECT * FROM memories ORDER BY dateTime DESC")
    fun observeAll(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE personId = :personId ORDER BY dateTime DESC")
    fun observeByPersonId(personId: String): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE memoryId = :memoryId")
    suspend fun getById(memoryId: String): MemoryEntity?
}
