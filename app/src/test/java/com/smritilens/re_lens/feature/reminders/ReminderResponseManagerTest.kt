package com.smritilens.re_lens.feature.reminders

import com.smritilens.re_lens.core.model.PatientResponse
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.model.RepeatRule
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import com.smritilens.re_lens.domain.repository.ReminderRepository
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [ReminderResponseManager] against a recording fake
 * [ReminderRepository]. No mocking framework, no Room, no DAO.
 */
class ReminderResponseManagerTest {

    @Test
    fun takenResponse_statusBecomesCompletedAndRecordsTaken() = runBlocking {
        val repo = FakeReminderRepository(reminder())
        val manager = ReminderResponseManager(repo)

        val result = manager.respond("rem-1", PatientResponse.TAKEN)

        assertSame(ReminderResponseResult.Responded, result)
        val updated = repo.updated.single()
        assertSame(ReminderStatus.COMPLETED, updated.status)
        assertSame(PatientResponse.TAKEN, updated.patientResponse)
    }

    @Test
    fun takenResponse_allOtherFieldsPreservedExactly() = runBlocking {
        val original = reminder(
            reminderId = "rem-9",
            title = "Take Lisinopril",
            description = "With breakfast",
            reminderTime = LocalDateTime.of(2026, 1, 10, 18, 30),
            repeatRule = RepeatRule.DAILY,
            medicineTag = "Lisinopril",
            patientResponse = PatientResponse.NOT_ASKED,
            addedByCaregiver = true
        )
        val repo = FakeReminderRepository(original)
        val manager = ReminderResponseManager(repo)

        manager.respond("rem-9", PatientResponse.TAKEN)

        val updated = repo.updated.single()
        assertEquals(original.reminderId, updated.reminderId)
        assertEquals(original.title, updated.title)
        assertEquals(original.description, updated.description)
        assertEquals(original.reminderTime, updated.reminderTime)
        assertEquals(original.repeatRule, updated.repeatRule)
        assertEquals(original.medicineTag, updated.medicineTag)
        assertEquals(original.addedByCaregiver, updated.addedByCaregiver)
        assertSame(ReminderStatus.COMPLETED, updated.status)
        assertSame(PatientResponse.TAKEN, updated.patientResponse)
    }

    @Test
    fun noResponse_statusBecomesDismissedAndRecordsNoResponse() = runBlocking {
        val repo = FakeReminderRepository(reminder())
        val manager = ReminderResponseManager(repo)

        val result = manager.respond("rem-1", PatientResponse.NO_RESPONSE)

        assertSame(ReminderResponseResult.Responded, result)
        val updated = repo.updated.single()
        assertSame(ReminderStatus.DISMISSED, updated.status)
        assertSame(PatientResponse.NO_RESPONSE, updated.patientResponse)
    }

    @Test
    fun refusedResponse_statusBecomesDismissedAndRecordsRefused() = runBlocking {
        val repo = FakeReminderRepository(reminder())
        val manager = ReminderResponseManager(repo)

        val result = manager.respond("rem-1", PatientResponse.REFUSED)

        assertSame(ReminderResponseResult.Responded, result)
        val updated = repo.updated.single()
        assertSame(ReminderStatus.DISMISSED, updated.status)
        assertSame(PatientResponse.REFUSED, updated.patientResponse)
    }

    @Test
    fun missingReminder_returnsNotFound_noUpdate() = runBlocking {
        val repo = FakeReminderRepository(reminder(reminderId = "rem-2"))
        val manager = ReminderResponseManager(repo)

        val result = manager.respond("rem-1", PatientResponse.TAKEN)

        assertSame(ReminderResponseResult.NotFound, result)
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun nonActiveReminder_returnsNotActive_noUpdate() = runBlocking {
        val repo = FakeReminderRepository(reminder(status = ReminderStatus.DISMISSED))
        val manager = ReminderResponseManager(repo)

        val result = manager.respond("rem-1", PatientResponse.TAKEN)

        assertSame(ReminderResponseResult.NotActive, result)
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun completedReminder_secondResponseIsNoOp_singleWriteOnly() = runBlocking {
        val repo = FakeReminderRepository(reminder())
        val manager = ReminderResponseManager(repo)

        val first = manager.respond("rem-1", PatientResponse.TAKEN)
        val second = manager.respond("rem-1", PatientResponse.TAKEN)

        assertSame(ReminderResponseResult.Responded, first)
        assertSame(ReminderResponseResult.NotActive, second)
        assertEquals(1, repo.updated.size)
    }

    @Test
    fun cancelledReminder_noOp() = runBlocking {
        val repo = FakeReminderRepository(reminder(status = ReminderStatus.CANCELLED))
        val manager = ReminderResponseManager(repo)

        val result = manager.respond("rem-1", PatientResponse.NO_RESPONSE)

        assertSame(ReminderResponseResult.NotActive, result)
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun repositoryUpdateFailure_returnsFailed_noPartialWrite() = runBlocking {
        val repo = FakeReminderRepository(reminder()).apply { failUpdate = true }
        val manager = ReminderResponseManager(repo)

        val result = manager.respond("rem-1", PatientResponse.TAKEN)

        assertSame(ReminderResponseResult.Failed, result)
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun repositoryGetFailure_returnsFailed() = runBlocking {
        val repo = FakeReminderRepository(reminder()).apply { failGet = true }
        val manager = ReminderResponseManager(repo)

        val result = manager.respond("rem-1", PatientResponse.TAKEN)

        assertSame(ReminderResponseResult.Failed, result)
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun cancellationFromGet_rethrownUnchanged() {
        val repo = FakeReminderRepository(reminder()).apply { cancelOnGet = true }
        val manager = ReminderResponseManager(repo)

        assertThrows(CancellationException::class.java) {
            runBlocking { manager.respond("rem-1", PatientResponse.TAKEN) }
        }
    }

    @Test
    fun cancellationFromUpdate_rethrownUnchanged() {
        val repo = FakeReminderRepository(reminder()).apply { cancelOnUpdate = true }
        val manager = ReminderResponseManager(repo)

        assertThrows(CancellationException::class.java) {
            runBlocking { manager.respond("rem-1", PatientResponse.TAKEN) }
        }
    }

    @Test
    fun dailyRecurringReminder_repeatRuleAndMedicineTagUnchanged() = runBlocking {
        val original = reminder(
            reminderId = "rem-7",
            repeatRule = RepeatRule.DAILY,
            medicineTag = "Atenolol"
        )
        val repo = FakeReminderRepository(original)
        val manager = ReminderResponseManager(repo)

        val result = manager.respond("rem-7", PatientResponse.NO_RESPONSE)

        assertSame(ReminderResponseResult.Responded, result)
        val updated = repo.updated.single()
        assertSame(RepeatRule.DAILY, updated.repeatRule)
        assertEquals("Atenolol", updated.medicineTag)
    }

    @Test
    fun notAsked_returnsNotApplicable_noUpdate() = runBlocking {
        val repo = FakeReminderRepository(reminder())
        val manager = ReminderResponseManager(repo)

        val result = manager.respond("rem-1", PatientResponse.NOT_ASKED)

        assertSame(ReminderResponseResult.NotApplicable, result)
        assertTrue(repo.updated.isEmpty())
        assertSame(PatientResponse.NOT_ASKED, repo.current?.patientResponse)
    }

    @Test
    fun respondedReminder_patientResponsePersistedForFollowUpRead() = runBlocking {
        val repo = FakeReminderRepository(reminder())
        val manager = ReminderResponseManager(repo)

        manager.respond("rem-1", PatientResponse.NO_RESPONSE)

        val reloaded = repo.current
        assertSame(ReminderStatus.DISMISSED, reloaded?.status)
        assertSame(PatientResponse.NO_RESPONSE, reloaded?.patientResponse)
    }

    private fun reminder(
        reminderId: String = "rem-1",
        title: String = "Take $reminderId",
        description: String? = null,
        reminderTime: LocalDateTime = LocalDateTime.of(2026, 1, 10, 18, 30),
        repeatRule: RepeatRule = RepeatRule.ONCE,
        status: ReminderStatus = ReminderStatus.ACTIVE,
        medicineTag: String? = null,
        patientResponse: PatientResponse = PatientResponse.NOT_ASKED,
        addedByCaregiver: Boolean = true
    ): ReminderEntity = ReminderEntity(
        reminderId = reminderId,
        title = title,
        description = description,
        reminderTime = reminderTime,
        repeatRule = repeatRule,
        status = status,
        medicineTag = medicineTag,
        patientResponse = patientResponse,
        addedByCaregiver = addedByCaregiver
    )

    private class FakeReminderRepository(
        initial: ReminderEntity? = null
    ) : ReminderRepository {

        var current: ReminderEntity? = initial
            private set
        val updated = mutableListOf<ReminderEntity>()
        var failGet = false
        var failUpdate = false
        var cancelOnGet = false
        var cancelOnUpdate = false

        private val remindersFlow = MutableStateFlow(listOfNotNull(initial))

        override fun observeAll(): Flow<List<ReminderEntity>> = remindersFlow

        override suspend fun getById(reminderId: String): ReminderEntity? {
            if (cancelOnGet) throw CancellationException("cancel on get")
            if (failGet) throw RuntimeException("get failed")
            return current?.takeIf { it.reminderId == reminderId }
        }

        override suspend fun insert(reminder: ReminderEntity): Long {
            if (cancelOnGet) throw CancellationException("cancel")
            if (failGet) throw RuntimeException("insert failed")
            current = reminder
            remindersFlow.value = listOf(reminder)
            return 1L
        }

        override suspend fun update(reminder: ReminderEntity) {
            if (cancelOnUpdate) throw CancellationException("cancel on update")
            if (failUpdate) throw RuntimeException("update failed")
            updated += reminder
            current = reminder
            remindersFlow.value = listOf(reminder)
        }

        override suspend fun delete(reminder: ReminderEntity) {
            current = null
            remindersFlow.value = emptyList()
        }
    }
}
