package com.smritilens.re_lens.core.sync

/** A shared record versioned by its last edit, used to detect divergence. */
data class VersionedItem<T>(
    val id: String,
    val updatedAt: java.time.LocalDateTime,
    val data: T
)

/** The two parties that can own a synced record. */
enum class SyncParty { PATIENT, CAREGIVER }

/**
 * Deterministic conflict resolution for records edited on both devices.
 *
 * A conflict exists only when the two versions were updated at different times
 * **and** carry different content; identical content is never a conflict no
 * matter the timestamps. Resolution is last-writer-wins, with ties broken
 * toward the explicitly preferred party.
 */
class ConflictResolver {

    fun hasConflict(local: VersionedItem<*>, remote: VersionedItem<*>): Boolean =
        local.updatedAt != remote.updatedAt && local.data != remote.data

    fun <T> resolve(
        local: VersionedItem<T>,
        remote: VersionedItem<T>,
        preferred: SyncParty
    ): VersionedItem<T> = when {
        local.updatedAt.isAfter(remote.updatedAt) -> local
        remote.updatedAt.isAfter(local.updatedAt) -> remote
        else -> if (preferred == SyncParty.PATIENT) local else remote
    }
}
