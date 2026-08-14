package com.smritilens.re_lens.feature.reminders

import com.smritilens.re_lens.core.model.PatientResponse
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import com.smritilens.re_lens.domain.repository.ReminderRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/**
 * Result of a [ReminderResponseManager.respond] attempt.
 *
 * @property Responded the reminder was [ReminderStatus.ACTIVE] and has been
 *   persisted with the mapped [ReminderStatus] and [PatientResponse]; the
 *   scheduling coordinator cancels its alarm on the next database emission.
 * @property NotFound no reminder exists for the given id (for example it was
 *   deleted between notification and tap) — nothing was written.
 * @property NotActive the reminder exists but is not [ReminderStatus.ACTIVE];
 *   it is already completed, dismissed or cancelled, so nothing is written.
 * @property NotApplicable the given [PatientResponse] carries no state
 *   transition ([PatientResponse.NOT_ASKED]) — nothing was written.
 * @property Failed the repository rejected the write; no platform or exception
 *   details leak through this seam.
 */
sealed interface ReminderResponseResult {
    data object Responded : ReminderResponseResult
    data object NotFound : ReminderResponseResult
    data object NotActive : ReminderResponseResult
    data object NotApplicable : ReminderResponseResult
    data object Failed : ReminderResponseResult
}

/**
 * Application seam between the notification response actions and the persisted
 * `reminders` table for recording how the patient answered a fired reminder.
 *
 * Each supported [PatientResponse] maps onto a state transition:
 *
 *  - [PatientResponse.TAKEN] -> [ReminderStatus.COMPLETED]
 *  - [PatientResponse.NO_RESPONSE] -> [ReminderStatus.DISMISSED]
 *  - [PatientResponse.REFUSED] -> [ReminderStatus.DISMISSED]
 *  - [PatientResponse.NOT_ASKED] -> no transition ([ReminderResponseResult.NotApplicable])
 *
 * The manager speaks only through [ReminderRepository] — never the DAO — and
 * performs a read-then-update that preserves every [ReminderEntity] field: only
 * the [ReminderEntity.status] and [ReminderEntity.patientResponse] change.
 * Cancelling the pending alarm is intentionally **not** this manager's job — the
 * Task 5.13 `ReminderSchedulingCoordinator` observes the database and cancels
 * alarms for reminders that are no longer ACTIVE.
 *
 * [CancellationException] is always rethrown unchanged; every other failure is
 * normalized to [ReminderResponseResult.Failed] so no SQL, stack trace or
 * exception text can reach the UI.
 */
class ReminderResponseManager @Inject constructor(
    private val reminderRepository: ReminderRepository
) {

    /**
     * Records [response] for [reminderId] when it currently exists and is
     * [ReminderStatus.ACTIVE]. Safe to call repeatedly: a reminder that is no
     * longer ACTIVE yields [ReminderResponseResult.NotActive] and never
     * triggers a write.
     */
    suspend fun respond(reminderId: String, response: PatientResponse): ReminderResponseResult =
        try {
            val target = targetFor(response)
            if (target == null) {
                ReminderResponseResult.NotApplicable
            } else {
                val reminder = reminderRepository.getById(reminderId)
                if (reminder == null) {
                    ReminderResponseResult.NotFound
                } else if (reminder.status != ReminderStatus.ACTIVE) {
                    ReminderResponseResult.NotActive
                } else {
                    reminderRepository.update(
                        reminder.copy(
                            status = target.status,
                            patientResponse = target.response
                        )
                    )
                    ReminderResponseResult.Responded
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ReminderResponseResult.Failed
        }

    private fun targetFor(response: PatientResponse): Target? = when (response) {
        PatientResponse.TAKEN -> Target(ReminderStatus.COMPLETED, PatientResponse.TAKEN)
        PatientResponse.NO_RESPONSE -> Target(ReminderStatus.DISMISSED, PatientResponse.NO_RESPONSE)
        PatientResponse.REFUSED -> Target(ReminderStatus.DISMISSED, PatientResponse.REFUSED)
        PatientResponse.NOT_ASKED -> null
    }

    private data class Target(val status: ReminderStatus, val response: PatientResponse)
}
