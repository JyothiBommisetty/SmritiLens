package com.smritilens.re_lens.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.smritilens.re_lens.data.local.entity.PersonEntity
import com.smritilens.re_lens.data.local.entity.PersonWithFaceCount
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonDao {

    @Insert
    suspend fun insert(person: PersonEntity): Long

    @Update
    suspend fun update(person: PersonEntity)

    @Delete
    suspend fun delete(person: PersonEntity)

    @Query("SELECT * FROM people ORDER BY name ASC")
    fun observeAll(): Flow<List<PersonEntity>>

    @Query(
        """
        SELECT p.*, COUNT(fc.captureId) AS faceAngleCount
        FROM people p
        LEFT JOIN face_captures fc ON p.personId = fc.personId
        GROUP BY p.personId
        ORDER BY p.name ASC
        """
    )
    fun observeAllWithFaceCount(): Flow<List<PersonWithFaceCount>>

    @Query("SELECT * FROM people WHERE personId = :personId")
    fun observeById(personId: String): Flow<PersonEntity?>

    @Query("SELECT * FROM people WHERE personId = :personId")
    suspend fun getById(personId: String): PersonEntity?

    @Query("SELECT * FROM people WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun getByName(name: String): PersonEntity?
}
