package com.smritilens.re_lens.core.sync

import java.time.LocalDateTime

/** Outcome of delivering a payload to the remote caregiver device. */
sealed interface TransportResult {
    data class Delivered(val payloadId: String, val receivedAt: LocalDateTime) : TransportResult
    data class Rejected(val reason: String) : TransportResult
}

/**
 * Seam for the eventual pairing/transport mechanism (encrypted device-to-
 * device channel, relay, etc.).
 *
 * There is deliberately **no production implementation** yet: this repository
 * has no networking layer and the directive forbids inventing one. The sync
 * domain is fully specified against this interface, and
 * [SyncTransportProvider.current] returns `null` until a real transport is
 * implemented — so `SyncEngine.sync` reports an honest "not configured" error
 * instead of pretending to transmit data.
 */
interface SyncTransport {
    suspend fun send(payload: SyncPayload): TransportResult
}

/** Supplies the currently active transport, or `null` when none is available. */
interface SyncTransportProvider {
    fun current(): SyncTransport?
}
