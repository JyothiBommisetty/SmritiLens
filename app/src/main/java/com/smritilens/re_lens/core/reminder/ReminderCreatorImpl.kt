package com.smritilens.re_lens.core.reminder

import com.smritilens.re_lens.core.model.PatientResponse
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.model.RepeatRule
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import com.smritilens.re_lens.domain.repository.ReminderRepository
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException

/**
 * Default [ReminderCreator].
 *
 * Validation is deliberate and minimal:
 *  - the title must be non-blank after trimming (it is stored trimmed);
 *  - [scheduledTime] must be strictly after the supplied [now], so a one-time
 *    reminder is never created already-dead and recurring reminders start from
 *    a coherent base time.
 *
 * The persisted entity keeps the same defaults the conversation-derived path
 * uses ([ReminderStatus.ACTIVE], `medicineTag = null`,
 * [PatientResponse.NOT_ASKED], `addedByCaregiver = false`). Unlike that path,
 * the recurrence is **not** forced to [RepeatRule.ONCE] — the patient's chosen
 * rule is stored verbatim, and the existing [ReminderScheduler] already
 * computes the correct next fire time for every [RepeatRule].
 *
 * Persistence failures surface as [ReminderCreateResult.Failed] (never an
 * exception); [CancellationException] always rethrows unchanged.
 */
@Singleton
class ReminderCreatorImpl @Inject constructor(
    private val reminderRepository: ReminderRepository,
    private val reminderIdGenerator: ReminderIdGenerator
) : ReminderCreator {

    override suspend fun create(
        title: String,
        description: String?,
        scheduledTime: LocalDateTime,
        repeatRule: RepeatRule,
        now: LocalDateTime
    ): ReminderCreateResult {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) return ReminderCreateResult.InvalidInput(
            ReminderCreateResult.InvalidReason.BLANK_TITLE
        )
        if (!scheduledTime.isAfter(now)) return ReminderCreateResult.InvalidInput(
            ReminderCreateResult.InvalidReason.PAST_TIME
        )

        val entity = ReminderEntity(
            reminderId = reminderIdGenerator.generate(),
            title = trimmedTitle,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            reminderTime = scheduledTime,
            repeatRule = repeatRule,
            status = ReminderStatus.ACTIVE,
            medicineTag = null,
            patientResponse = PatientResponse.NOT_ASKED,
            addedByCaregiver = false
        )

        return try {
            reminderRepository.insert(entity)
            ReminderCreateResult.Created(entity)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ReminderCreateResult.Failed
        }
    }
}
