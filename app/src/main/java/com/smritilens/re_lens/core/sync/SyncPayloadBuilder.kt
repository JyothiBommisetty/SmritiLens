package com.smritilens.re_lens.core.sync

import java.time.LocalDateTime

/**
 * Assembles [SyncPayload]s from a [SyncSnapshot].
 *
 * The payload is ordered canonically (memories, then unknown people, then
 * reminders, each by id) so both devices serialize identical snapshots
 * identically — a stable ordering that reconciliation can rely on.
 */
class SyncPayloadBuilder {

    /** Flattens a snapshot into its items, in canonical [rank] order. */
    fun itemsFrom(snapshot: SyncSnapshot): List<SyncItem> =
        buildList {
            addAll(snapshot.memories)
            addAll(snapshot.unknownPeople)
            addAll(snapshot.reminders)
        }.sortedWith(compareBy<SyncItem> { it.rank() }.thenBy { it.id })

    fun build(
        payloadId: String,
        patientDeviceId: String,
        caregiverDeviceId: String,
        createdAt: LocalDateTime,
        items: List<SyncItem>
    ): SyncPayload = SyncPayload(
        payloadId = payloadId,
        patientDeviceId = patientDeviceId,
        caregiverDeviceId = caregiverDeviceId,
        createdAt = createdAt,
        items = items.sortedWith(
            compareBy<SyncItem> { it.rank() }.thenBy { it.id }
        )
    )

    private fun SyncItem.rank(): Int = when (this) {
        is SyncItem.Memory -> 0
        is SyncItem.UnknownPerson -> 1
        is SyncItem.Reminder -> 2
    }
}
