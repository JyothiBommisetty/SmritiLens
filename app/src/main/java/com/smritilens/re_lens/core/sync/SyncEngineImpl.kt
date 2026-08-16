package com.smritilens.re_lens.core.sync

import com.smritilens.re_lens.core.ai.contracts.SyncEngine
import com.smritilens.re_lens.core.common.OperationResult

/**
 * Production [SyncEngine]: delegates every pass to [SyncCoordinator]. No
 * transport is bound yet, so in practice each call returns an honest
 * "not configured" error — no fake sync is ever produced.
 */
class SyncEngineImpl(
    private val coordinator: SyncCoordinator
) : SyncEngine {

    override suspend fun sync(
        patientDeviceId: String,
        caregiverDeviceId: String
    ): OperationResult<SyncResult> =
        coordinator.synchronize(patientDeviceId, caregiverDeviceId)
}
