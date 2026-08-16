package com.smritilens.re_lens.core.sync

/**
 * The only [SyncTransportProvider] until a real transport is implemented.
 * It always reports that no transport exists, which keeps `SyncEngine.sync`
 * honest: every call fails with "not configured" instead of faking delivery.
 */
object NoSyncTransportProvider : SyncTransportProvider {
    override fun current(): SyncTransport? = null
}
