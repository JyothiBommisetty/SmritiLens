package com.smritilens.re_lens.core.sync

import com.smritilens.re_lens.core.common.OperationResult
import java.time.LocalDateTime
import java.util.UUID
import kotlinx.coroutines.CancellationException

/**
 * Orchestrates one sync pass: obtains the active transport, reads a local
 * snapshot, builds and sends the payload, records the outcome.
 *
 * Honesty rule: if no transport is configured the pass fails immediately with
 * an error — it never fabricates a delivery, and it does not even spend time
 * assembling a payload no one could receive.
 */
class SyncCoordinator(
    private val transportProvider: SyncTransportProvider,
    private val dataGateway: SyncDataGateway,
    private val payloadBuilder: SyncPayloadBuilder,
    private val statusStore: SyncStatusStore,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val now: () -> LocalDateTime = { LocalDateTime.now() }
) {

    suspend fun synchronize(
        patientDeviceId: String,
        caregiverDeviceId: String
    ): OperationResult<SyncResult> {
        val transport = transportProvider.current()
        if (transport == null) {
            statusStore.recordUnavailable("Caregiver sync is not configured yet.")
            return OperationResult.Error("No sync transport is configured.")
        }

        return try {
            val payload = payloadBuilder.build(
                payloadId = idGenerator(),
                patientDeviceId = patientDeviceId,
                caregiverDeviceId = caregiverDeviceId,
                createdAt = now(),
                items = payloadBuilder.itemsFrom(dataGateway.snapshot())
            )
            when (val result = transport.send(payload)) {
                is TransportResult.Delivered -> {
                    val syncResult = SyncResult(
                        lastSyncedAt = result.receivedAt,
                        itemsSynced = payload.items.size,
                        conflictsResolved = 0
                    )
                    statusStore.recordSuccess(syncResult)
                    OperationResult.Success(syncResult)
                }

                is TransportResult.Rejected -> {
                    statusStore.recordUnavailable("Sync was rejected.")
                    OperationResult.Error("Sync was rejected: ${result.reason}")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            statusStore.recordUnavailable("Sync failed.")
            OperationResult.Error("Sync failed.", e)
        }
    }
}
