package com.smritilens.re_lens.domain.repository

import com.smritilens.re_lens.data.local.entity.FaceCaptureEntity
import kotlinx.coroutines.flow.Flow

interface FaceCaptureRepository {

    fun observeByPersonId(personId: String): Flow<List<FaceCaptureEntity>>

    /** Every persisted capture image path, used to detect orphaned files on disk. */
    fun observeAllImagePaths(): Flow<List<String>>

    suspend fun insert(capture: FaceCaptureEntity): Long

    suspend fun deleteByPersonId(personId: String)
}
