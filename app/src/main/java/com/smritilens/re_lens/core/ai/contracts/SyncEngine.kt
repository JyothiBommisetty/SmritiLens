package com.smritilens.re_lens.core.ai.contracts

import com.smritilens.re_lens.core.common.OperationResult
import com.smritilens.re_lens.core.sync.SyncResult

interface SyncEngine {
    suspend fun sync(patientDeviceId: String, caregiverDeviceId: String): OperationResult<SyncResult>
}
