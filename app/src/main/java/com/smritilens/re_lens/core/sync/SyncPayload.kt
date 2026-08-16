package com.smritilens.re_lens.core.sync

import java.time.LocalDateTime

/**
 * A self-contained bundle of caregiver-relevant context prepared on the
 * patient device and destined for a paired caregiver device.
 *
 * The payload is transport-independent: it is nothing more than a versioned,
 * ordered list of [SyncItem]s plus the two device identities. No networking or
 * pairing protocol is assumed here — [SyncTransport] is the only thing that
 * knows how to move it.
 */
data class SyncPayload(
    val payloadId: String,
    val patientDeviceId: String,
    val caregiverDeviceId: String,
    val createdAt: LocalDateTime,
    val items: List<SyncItem>
)

/** One caregiver-relevant record shared from the patient device. */
sealed interface SyncItem {

    val id: String

    /** A stored memory with its summary and keywords, so a caregiver can review
     *  the patient's day at a glance. */
    data class Memory(
        override val id: String,
        val summary: String,
        val keywords: List<String>,
        val occurredAt: LocalDateTime
    ) : SyncItem

    /** An unrecognized face encounter awaiting caregiver review. */
    data class UnknownPerson(
        override val id: String,
        val conversationSummary: String?,
        val capturedAt: LocalDateTime
    ) : SyncItem

    /** A reminder that may need caregiver attention. */
    data class Reminder(
        override val id: String,
        val title: String,
        val reminderTime: LocalDateTime,
        val status: String
    ) : SyncItem
}
