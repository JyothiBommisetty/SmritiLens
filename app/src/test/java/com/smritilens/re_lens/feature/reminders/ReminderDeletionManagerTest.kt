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
 * Pure-JVM tests for [ReminderDeletionManager] against a recording fake
 * [ReminderRepository]. No mocking framework, no Room, no DAO.
 */
class ReminderDeletionManagerTest {

    @Test
    fun existingReminder_isDeleted() = runBlocking {
        val repo = FakeReminderRepository(reminder())
        val manager = ReminderDeletionManager(repo)

        val result = manager.delete("rem-1")

        assertSame(ReminderDeletionResult.Deleted, result)
        assertTrue(repo.deleted.isNotEmpty())
        assertTrue(repo.current == null)
    }

    @Test
    fun deleteCalledWithCorrectId() = runBlocking {
        val original = reminder(reminderId = "rem-42")
        val repo = FakeReminderRepository(original)
        val manager = ReminderDeletionManager(repo)

        manager.delete("rem-42")

        val deleted = repo.deleted.single()
        assertSame(original, deleted)
        assertEquals("rem-42", deleted.reminderId)
    }

    @Test
    fun missingReminder_returnsNotFound() = runBlocking {
        val repo = FakeReminderRepository(reminder(reminderId = "rem-2"))
        val manager = ReminderDeletionManager(repo)

        val result = manager.delete("rem-1")

        assertSame(ReminderDeletionResult.NotFound, result)
    }

    @Test
    fun missingReminder_noDeleteCalled() = runBlocking {
        val repo = FakeReminderRepository(reminder(reminderId = "rem-2"))
        val manager = ReminderDeletionManager(repo)

        manager.delete("rem-1")

        assertTrue(repo.deleted.isEmpty())
    }

    @Test
    fun repositoryGetFailure_returnsFailed() = runBlocking {
        val repo = FakeReminderRepository(reminder()).apply { failGet = true }
        val manager = ReminderDeletionManager(repo)

        val result = manager.delete("rem-1")

        assertSame(ReminderDeletionResult.Failed, result)
        assertTrue(repo.deleted.isEmpty())
    }

    @Test
    fun repositoryDeleteFailure_returnsFailed() = runBlocking {
        val repo = FakeReminderRepository(reminder()).apply { failDelete = true }
        val manager = ReminderDeletionManager(repo)

        val result = manager.delete("rem-1")

        assertSame(ReminderDeletionResult.Failed, result)
        assertTrue(repo.deleted.isEmpty())
    }

    @Test
    fun cancellationFromGet_rethrownUnchanged() {
        val repo = FakeReminderRepository(reminder()).apply { throwCancellationOnGet = true }
        val manager = ReminderDeletionManager(repo)

        assertThrows(CancellationException::class.java) {
            runBlocking { manager.delete("rem-1") }
        }
    }

    @Test
    fun cancellationFromDelete_rethrownUnchanged() {
        val repo = FakeReminderRepository(reminder()).apply { throwCancellationOnDelete = true }
        val manager = ReminderDeletionManager(repo)

        assertThrows(CancellationException::class.java) {
            runBlocking { manager.delete("rem-1") }
        }
    }

    @Test
    fun activeReminder_isDeleted() = runBlocking {
        val repo = FakeReminderRepository(reminder(status = ReminderStatus.ACTIVE))
        val manager = ReminderDeletionManager(repo)

        val result = manager.delete("rem-1")

        assertSame(ReminderDeletionResult.Deleted, result)
        assertSame(ReminderStatus.ACTIVE, repo.deleted.single().status)
    }

    @Test
    fun completedReminder_isDeleted() = runBlocking {
        val repo = FakeReminderRepository(reminder(status = ReminderStatus.COMPLETED))
        val manager = ReminderDeletionManager(repo)

        val result = manager.delete("rem-1")

        assertSame(ReminderDeletionResult.Deleted, result)
        assertSame(ReminderStatus.COMPLETED, repo.deleted.single().status)
    }

    @Test
    fun recurringReminder_isDeleted() = runBlocking {
        val original = reminder(repeatRule = RepeatRule.DAILY)
        val repo = FakeReminderRepository(original)
        val manager = ReminderDeletionManager(repo)

        val result = manager.delete("rem-1")

        assertSame(ReminderDeletionResult.Deleted, result)
        val deleted = repo.deleted.single()
        assertSame(original, deleted)
        assertSame(RepeatRule.DAILY, deleted.repeatRule)
    }

    @Test
    fun deletedReminder_allFieldsUntouched() = runBlocking {
        val original = reminder(
            reminderId = "rem-9",
            title = "Take Lisinopril",
            description = "With breakfast",
            reminderTime = LocalDateTime.of(2026, 1, 10, 18, 30),
            repeatRule = RepeatRule.DAILY,
            status = ReminderStatus.ACTIVE,
            medicineTag = "Lisinopril",
            patientResponse = PatientResponse.NOT_ASKED,
            addedByCaregiver = true
        )
        val repo = FakeReminderRepository(original)
        val manager = ReminderDeletionManager(repo)

        manager.delete("rem-9")

        val deleted = repo.deleted.single()
        assertSame(original, deleted)
        assertEquals(original.reminderId, deleted.reminderId)
        assertEquals(original.title, deleted.title)
        assertEquals(original.description, deleted.description)
        assertEquals(original.reminderTime, deleted.reminderTime)
        assertEquals(original.repeatRule, deleted.repeatRule)
        assertEquals(original.status, deleted.status)
        assertEquals(original.medicineTag, deleted.medicineTag)
        assertEquals(original.patientResponse, deleted.patientResponse)
        assertEquals(original.addedByCaregiver, deleted.addedByCaregiver)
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
        val deleted = mutableListOf<ReminderEntity>()
        var failGet = false
        var failDelete = false
        var throwCancellationOnGet = false
        var throwCancellationOnDelete = false

        private val remindersFlow = MutableStateFlow(listOfNotNull(initial))

        override fun observeAll(): Flow<List<ReminderEntity>> = remindersFlow

        override suspend fun getById(reminderId: String): ReminderEntity? {
            if (throwCancellationOnGet) throw CancellationException("cancel on get")
            if (failGet) throw RuntimeException("get failed")
            return current?.takeIf { it.reminderId == reminderId }
        }

        override suspend fun insert(reminder: ReminderEntity): Long {
            current = reminder
            remindersFlow.value = listOf(reminder)
            return 1L
        }

        override suspend fun update(reminder: ReminderEntity) {
            current = reminder
            remindersFlow.value = listOf(reminder)
        }

        override suspend fun delete(reminder: ReminderEntity) {
            if (throwCancellationOnDelete) throw CancellationException("cancel on delete")
            if (failDelete) throw RuntimeException("delete failed")
            deleted += reminder
            current = null
            remindersFlow.value = emptyList()
        }
    }
}
