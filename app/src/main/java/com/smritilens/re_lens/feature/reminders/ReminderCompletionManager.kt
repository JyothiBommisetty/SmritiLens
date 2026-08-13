package com.smritilens.re_lens.feature.reminders

import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import com.smritilens.re_lens.domain.repository.ReminderRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/**
 * Result of a [ReminderCompletionManager.complete] attempt.
 *
 * @property Completed the reminder was [ReminderStatus.ACTIVE] and has been
 *   persisted as [ReminderStatus.COMPLETED]; the scheduling coordinator
 *   cancels its alarm on the next database emission.
 * @property NotFound no reminder exists for the given id (for example it was
 *   deleted between display and tap) — nothing was written.
 * @property NotActive the reminder exists but is not [ReminderStatus.ACTIVE];
 *   it is already completed, dismissed or cancelled, so nothing is written.
 * @property Failed the repository rejected the write; no platform or exception
 *   details leak through this seam.
 */
sealed interface ReminderCompletionResult {
    data object Completed : ReminderCompletionResult
    data object NotFound : ReminderCompletionResult
    data object NotActive : ReminderCompletionResult
    data object Failed : ReminderCompletionResult
}

/**
 * Application seam between the Reminders list and the persisted `reminders`
 * table for completing an ACTIVE reminder.
 *
 * The manager speaks only through [ReminderRepository] — never the DAO — and
 * performs a read-then-update that preserves every [ReminderEntity] field: only
 * the [ReminderEntity.status] changes, to [ReminderStatus.COMPLETED]. Cancelling
 * the pending alarm is intentionally **not** this manager's job — the Task 5.13
 * `ReminderSchedulingCoordinator` observes the database and cancels alarms for
 * reminders that are no longer ACTIVE.
 *
 * [CancellationException] is always rethrown unchanged; every other failure is
 * normalized to [ReminderCompletionResult.Failed] so no SQL, stack trace or
 * exception text can reach the UI.
 */
class ReminderCompletionManager @Inject constructor(
    private val reminderRepository: ReminderRepository
) {

    /**
     * Marks [reminderId] as [ReminderStatus.COMPLETED] when it currently exists
     * and is [ReminderStatus.ACTIVE]. Safe to call repeatedly: a reminder that
     * is no longer ACTIVE yields [ReminderCompletionResult.NotActive] and never
     * triggers a write.
     */
    suspend fun complete(reminderId: String): ReminderCompletionResult =
        try {
            val reminder = reminderRepository.getById(reminderId)
            if (reminder == null) {
                ReminderCompletionResult.NotFound
            } else if (reminder.status != ReminderStatus.ACTIVE) {
                ReminderCompletionResult.NotActive
            } else {
                reminderRepository.update(reminder.copy(status = ReminderStatus.COMPLETED))
                ReminderCompletionResult.Completed
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ReminderCompletionResult.Failed
        }
}
