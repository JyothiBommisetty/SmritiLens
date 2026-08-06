package com.smritilens.re_lens.domain.repository

import com.smritilens.re_lens.data.local.entity.FaceCaptureEntity
import kotlinx.coroutines.flow.Flow

interface FaceCaptureRepository {

    fun observeByPersonId(personId: String): Flow<List<FaceCaptureEntity>>

    suspend fun insert(capture: FaceCaptureEntity): Long

    suspend fun deleteByPersonId(personId: String)
}
