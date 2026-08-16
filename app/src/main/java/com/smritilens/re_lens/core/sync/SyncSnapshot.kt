package com.smritilens.re_lens.core.sync

/**
 * A point-in-time read of the patient data that belongs in a sync payload.
 *
 * The gateway producing this snapshot decides which persisted records qualify
 * (e.g. pending unknown people, active reminders); the payload builder only
 * orders and frames them.
 */
data class SyncSnapshot(
    val memories: List<SyncItem.Memory> = emptyList(),
    val unknownPeople: List<SyncItem.UnknownPerson> = emptyList(),
    val reminders: List<SyncItem.Reminder> = emptyList()
)
