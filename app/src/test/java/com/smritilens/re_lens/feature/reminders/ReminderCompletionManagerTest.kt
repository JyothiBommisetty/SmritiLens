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
 * Pure-JVM tests for [ReminderCompletionManager] against a recording fake
 * [ReminderRepository]. No mocking framework, no Room, no DAO.
 */
class ReminderCompletionManagerTest {

    @Test
    fun activeReminder_statusBecomesCompleted() = runBlocking {
        val repo = FakeReminderRepository(reminder())
        val manager = ReminderCompletionManager(repo)

        val result = manager.complete("rem-1")

        assertSame(ReminderCompletionResult.Completed, result)
        val updated = repo.updated.single()
        assertSame(ReminderStatus.COMPLETED, updated.status)
    }

    @Test
    fun activeReminder_allOtherFieldsPreservedExactly() = runBlocking {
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
        val manager = ReminderCompletionManager(repo)

        manager.complete("rem-9")

        val updated = repo.updated.single()
        assertEquals(original.reminderId, updated.reminderId)
        assertEquals(original.title, updated.title)
        assertEquals(original.description, updated.description)
        assertEquals(original.reminderTime, updated.reminderTime)
        assertEquals(original.repeatRule, updated.repeatRule)
        assertEquals(original.medicineTag, updated.medicineTag)
        assertEquals(original.patientResponse, updated.patientResponse)
        assertEquals(original.addedByCaregiver, updated.addedByCaregiver)
        assertSame(ReminderStatus.COMPLETED, updated.status)
    }

    @Test
    fun dismissedReminder_noUpdate() = runBlocking {
        val repo = FakeReminderRepository(reminder(status = ReminderStatus.DISMISSED))
        val manager = ReminderCompletionManager(repo)

        val result = manager.complete("rem-1")

        assertSame(ReminderCompletionResult.NotActive, result)
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun missingReminder_returnsNotFound_noUpdate() = runBlocking {
        val repo = FakeReminderRepository(reminder(reminderId = "rem-2"))
        val manager = ReminderCompletionManager(repo)

        val result = manager.complete("rem-1")

        assertSame(ReminderCompletionResult.NotFound, result)
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun repositoryUpdateFailure_returnsFailed() = runBlocking {
        val repo = FakeReminderRepository(reminder()).apply { failUpdate = true }
        val manager = ReminderCompletionManager(repo)

        val result = manager.complete("rem-1")

        assertSame(ReminderCompletionResult.Failed, result)
    }

    @Test
    fun repositoryGetFailure_returnsFailed() = runBlocking {
        val repo = FakeReminderRepository(reminder()).apply { failGet = true }
        val manager = ReminderCompletionManager(repo)

        val result = manager.complete("rem-1")

        assertSame(ReminderCompletionResult.Failed, result)
    }

    @Test
    fun cancellationException_rethrownUnchanged() {
        val repo = FakeReminderRepository(reminder()).apply { throwCancellation = true }
        val manager = ReminderCompletionManager(repo)

        assertThrows(CancellationException::class.java) {
            runBlocking { manager.complete("rem-1") }
        }
    }

    @Test
    fun dailyRecurringReminder_becomesCompletedWithRepeatRuleUnchanged() = runBlocking {
        val repo = FakeReminderRepository(reminder(repeatRule = RepeatRule.DAILY))
        val manager = ReminderCompletionManager(repo)

        val result = manager.complete("rem-1")

        assertSame(ReminderCompletionResult.Completed, result)
        val updated = repo.updated.single()
        assertSame(ReminderStatus.COMPLETED, updated.status)
        assertSame(RepeatRule.DAILY, updated.repeatRule)
    }

    @Test
    fun completedReminder_secondCompletionIsNoOp() = runBlocking {
        val repo = FakeReminderRepository(reminder(status = ReminderStatus.COMPLETED))
        val manager = ReminderCompletionManager(repo)

        val result = manager.complete("rem-1")

        assertSame(ReminderCompletionResult.NotActive, result)
        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun cancelledReminder_noOp() = runBlocking {
        val repo = FakeReminderRepository(reminder(status = ReminderStatus.CANCELLED))
        val manager = ReminderCompletionManager(repo)

        val result = manager.complete("rem-1")

        assertSame(ReminderCompletionResult.NotActive, result)
        assertTrue(repo.updated.isEmpty())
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
        var throwCancellation = false

        private val remindersFlow = MutableStateFlow(listOfNotNull(initial))

        override fun observeAll(): Flow<List<ReminderEntity>> = remindersFlow

        override suspend fun getById(reminderId: String): ReminderEntity? {
            if (throwCancellation) throw CancellationException("cancel")
            if (failGet) throw RuntimeException("get failed")
            return current?.takeIf { it.reminderId == reminderId }
        }

        override suspend fun insert(reminder: ReminderEntity): Long {
            if (throwCancellation) throw CancellationException("cancel")
            current = reminder
            remindersFlow.value = listOf(reminder)
            return 1L
        }

        override suspend fun update(reminder: ReminderEntity) {
            if (throwCancellation) throw CancellationException("cancel")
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
