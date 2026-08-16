package com.smritilens.re_lens.core.sync

/**
 * Reads the patient data that belongs in a sync payload from local storage.
 *
 * This is the only sync component that touches persistence; it never transmits
 * anything. Implementations map repository rows into the pure [SyncItem] types.
 */
interface SyncDataGateway {
    suspend fun snapshot(): SyncSnapshot
}
