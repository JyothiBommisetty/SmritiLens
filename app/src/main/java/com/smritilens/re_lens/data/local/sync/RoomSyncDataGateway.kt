package com.smritilens.re_lens.data.local.sync

import com.smritilens.re_lens.core.model.CaregiverStatus
import com.smritilens.re_lens.core.sync.SyncDataGateway
import com.smritilens.re_lens.core.sync.SyncItem
import com.smritilens.re_lens.core.sync.SyncSnapshot
import com.smritilens.re_lens.domain.repository.MemoryRepository
import com.smritilens.re_lens.domain.repository.ReminderRepository
import com.smritilens.re_lens.domain.repository.UnknownPersonRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Production [SyncDataGateway]: reads the caregiver-relevant records through
 * the repository boundaries and maps them into pure [SyncItem]s. It only reads
 * local storage — transmission is entirely the transport's job.
 */
class RoomSyncDataGateway @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val unknownPersonRepository: UnknownPersonRepository,
    private val reminderRepository: ReminderRepository
) : SyncDataGateway {

    override suspend fun snapshot(): SyncSnapshot = SyncSnapshot(
        memories = memoryRepository.observeAll().first().map { entity ->
            SyncItem.Memory(
                id = entity.memoryId,
                summary = entity.summary,
                keywords = entity.keywords,
                occurredAt = entity.dateTime
            )
        },
        unknownPeople = unknownPersonRepository.observeAll().first()
            .filter { it.caregiverStatus != CaregiverStatus.APPROVED }
            .map { entity ->
                SyncItem.UnknownPerson(
                    id = entity.unknownPersonId,
                    conversationSummary = entity.conversationSummary,
                    capturedAt = entity.createdAt
                )
            },
        reminders = reminderRepository.observeAll().first().map { entity ->
            SyncItem.Reminder(
                id = entity.reminderId,
                title = entity.title,
                reminderTime = entity.reminderTime,
                status = entity.status.name
            )
        }
    )
}
