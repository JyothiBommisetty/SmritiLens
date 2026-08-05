package com.smritilens.re_lens.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.smritilens.re_lens.data.local.entity.PairConfigEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PairConfigDao {

    @Insert
    suspend fun insert(config: PairConfigEntity): Long

    @Update
    suspend fun update(config: PairConfigEntity)

    @Delete
    suspend fun delete(config: PairConfigEntity)

    @Query("SELECT * FROM pair_configs ORDER BY pairedAt DESC LIMIT 1")
    fun observeLatest(): Flow<PairConfigEntity?>

    @Query("SELECT * FROM pair_configs WHERE pairToken = :pairToken")
    suspend fun getById(pairToken: String): PairConfigEntity?
}
