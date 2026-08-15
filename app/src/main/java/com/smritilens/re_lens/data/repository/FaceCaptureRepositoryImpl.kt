package com.smritilens.re_lens.data.repository

import com.smritilens.re_lens.data.local.dao.FaceCaptureDao
import com.smritilens.re_lens.data.local.entity.FaceCaptureEntity
import com.smritilens.re_lens.domain.repository.FaceCaptureRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

class FaceCaptureRepositoryImpl @Inject constructor(
    private val faceCaptureDao: FaceCaptureDao
) : FaceCaptureRepository {

    override fun observeByPersonId(personId: String): Flow<List<FaceCaptureEntity>> =
        faceCaptureDao.observeByPersonId(personId)

    override fun observeAllImagePaths(): Flow<List<String>> =
        faceCaptureDao.observeAllImagePaths()

    override suspend fun insert(capture: FaceCaptureEntity): Long =
        faceCaptureDao.insert(capture)

    override suspend fun deleteByPersonId(personId: String) =
        faceCaptureDao.deleteByPersonId(personId)
}
