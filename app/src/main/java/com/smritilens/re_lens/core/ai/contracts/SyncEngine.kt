package com.smritilens.re_lens.core.ai.contracts

import com.smritilens.re_lens.core.ai.models.SyncResult
import com.smritilens.re_lens.core.common.OperationResult

interface SyncEngine {
    suspend fun sync(patientDeviceId: String, caregiverDeviceId: String): OperationResult<SyncResult>
}
