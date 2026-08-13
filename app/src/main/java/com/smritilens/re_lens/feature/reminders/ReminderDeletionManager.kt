package com.smritilens.re_lens.feature.reminders

import com.smritilens.re_lens.domain.repository.ReminderRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/**
 * Result of a [ReminderDeletionManager.delete] attempt.
 *
 * @property Deleted the reminder existed and has been removed from the
 *   persisted `reminders` table; the Task 5.13 scheduling coordinator cancels
 *   its alarm on the next database emission.
 * @property NotFound no reminder exists for the given id (for example it was
 *   deleted between display and tap) — nothing was written.
 * @property Failed the repository rejected the delete; no platform or exception
 *   details leak through this seam.
 */
sealed interface ReminderDeletionResult {
    data object Deleted : ReminderDeletionResult
    data object NotFound : ReminderDeletionResult
    data object Failed : ReminderDeletionResult
}

/**
 * Application seam between the Reminders list and the persisted `reminders`
 * table for deleting a reminder of any status.
 *
 * The manager speaks only through [ReminderRepository] — never the DAO — and
 * performs a read-then-delete that removes the row exactly as it is: no field
 * is modified before deletion. Cancelling the pending alarm is intentionally
 * **not** this manager's job — the Task 5.13 `ReminderSchedulingCoordinator`
 * observes the database and cancels alarms for reminders that are no longer
 * present.
 *
 * [CancellationException] is always rethrown unchanged; every other failure is
 * normalized to [ReminderDeletionResult.Failed] so no SQL, stack trace or
 * exception text can reach the UI.
 */
class ReminderDeletionManager @Inject constructor(
    private val reminderRepository: ReminderRepository
) {

    /**
     * Deletes [reminderId] when it currently exists. Safe to call repeatedly: a
     * reminder that is already gone yields [ReminderDeletionResult.NotFound] and
     * never triggers a write.
     */
    suspend fun delete(reminderId: String): ReminderDeletionResult =
        try {
            val reminder = reminderRepository.getById(reminderId)
            if (reminder == null) {
                ReminderDeletionResult.NotFound
            } else {
                reminderRepository.delete(reminder)
                ReminderDeletionResult.Deleted
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ReminderDeletionResult.Failed
        }
}
