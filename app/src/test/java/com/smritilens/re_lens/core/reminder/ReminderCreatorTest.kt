package com.smritilens.re_lens.core.reminder

import com.smritilens.re_lens.core.model.PatientResponse
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.model.RepeatRule
import com.smritilens.re_lens.data.local.entity.ReminderEntity
import com.smritilens.re_lens.domain.repository.ReminderRepository
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [ReminderCreatorImpl]. The repository is faked in-memory
 * and the id generator is fixed, so every outcome is deterministic.
 */
class ReminderCreatorTest {

    private val now = LocalDateTime.of(2026, 8, 15, 9, 0)
    private val scheduled = now.plusDays(1).withHour(18).withMinute(30)

    private fun creator(
        repo: FakeReminderRepository = FakeReminderRepository(),
        id: String = "rem-manual-1"
    ): ReminderCreatorImpl = ReminderCreatorImpl(
        reminderRepository = repo,
        reminderIdGenerator = FixedReminderIdGenerator(id)
    )

    @Test
    fun blankTitle_returnsBlankTitleAndNeverPersists() = runBlocking {
        val repo = FakeReminderRepository()
        val creator = creator(repo)

        val result = creator.create("   ", "note", scheduled, RepeatRule.ONCE, now)

        assertEquals(
            ReminderCreateResult.InvalidInput(
                ReminderCreateResult.InvalidReason.BLANK_TITLE
            ),
            result
        )
        assertTrue(repo.inserted.isEmpty())
    }

    @Test
    fun exactNowTime_returnsPastTimeAndNeverPersists() = runBlocking {
        val repo = FakeReminderRepository()
        val creator = creator(repo)

        val result = creator.create("Take pills", null, now, RepeatRule.ONCE, now)

        assertEquals(
            ReminderCreateResult.InvalidInput(
                ReminderCreateResult.InvalidReason.PAST_TIME
            ),
            result
        )
        assertTrue(repo.inserted.isEmpty())
    }

    @Test
    fun pastTime_returnsPastTimeAndNeverPersists() = runBlocking {
        val repo = FakeReminderRepository()
        val creator = creator(repo)

        val result = creator.create(
            "Take pills",
            null,
            now.minusMinutes(1),
            RepeatRule.ONCE,
            now
        )

        assertEquals(
            ReminderCreateResult.InvalidInput(
                ReminderCreateResult.InvalidReason.PAST_TIME
            ),
            result
        )
        assertTrue(repo.inserted.isEmpty())
    }

    @Test
    fun validReminder_mapsEveryFieldAndPersists() = runBlocking {
        val repo = FakeReminderRepository()
        val creator = creator(repo, id = "generated-id-1")

        val result = creator.create(
            title = "  Take pills  ",
            description = "  With food  ",
            scheduledTime = scheduled,
            repeatRule = RepeatRule.DAILY,
            now = now
        )

        val entity = (result as ReminderCreateResult.Created).reminder
        assertEquals("generated-id-1", entity.reminderId)
        assertEquals("Take pills", entity.title)
        assertEquals("With food", entity.description)
        assertEquals(scheduled, entity.reminderTime)
        assertEquals(RepeatRule.DAILY, entity.repeatRule)
        assertEquals(ReminderStatus.ACTIVE, entity.status)
        assertNull(entity.medicineTag)
        assertEquals(PatientResponse.NOT_ASKED, entity.patientResponse)
        assertFalse(entity.addedByCaregiver)
        assertEquals(listOf(entity), repo.inserted)
    }

    @Test
    fun eachRepeatRule_isPersistedVerbatim() = runBlocking {
        listOf(
            RepeatRule.ONCE,
            RepeatRule.DAILY,
            RepeatRule.WEEKLY,
            RepeatRule.MONTHLY
        ).forEach { rule ->
            val repo = FakeReminderRepository()
            val creator = creator(repo)

            val result = creator.create("Rule check", null, scheduled, rule, now)

            assertEquals(
                rule,
                (result as ReminderCreateResult.Created).reminder.repeatRule
            )
        }
    }

    @Test
    fun blankDescription_isStoredAsNull() = runBlocking {
        val creator = creator()

        val result = creator.create("Take pills", "   ", scheduled, RepeatRule.ONCE, now)

        assertNull((result as ReminderCreateResult.Created).reminder.description)
    }

    @Test
    fun repositoryFailure_returnsFailed() = runBlocking {
        val repo = FakeReminderRepository().apply { failOnInsert = true }
        val creator = creator(repo)

        val result = creator.create("Take pills", null, scheduled, RepeatRule.ONCE, now)

        assertEquals(ReminderCreateResult.Failed, result)
        assertTrue(repo.inserted.isEmpty())
    }

    @Test
    fun cancellation_isRethrownNotSwallowed() = runBlocking {
        val repo = FakeReminderRepository().apply { cancelOnInsert = true }
        val creator = creator(repo)

        try {
            creator.create("Take pills", null, scheduled, RepeatRule.ONCE, now)
            throw AssertionError("Expected CancellationException to propagate")
        } catch (expected: CancellationException) {
            assertEquals("cancelled", expected.message)
        }
    }

    private class FixedReminderIdGenerator(
        private val id: String
    ) : ReminderIdGenerator {
        override fun generate(): String = id
    }

    private class FakeReminderRepository : ReminderRepository {
        val inserted = mutableListOf<ReminderEntity>()
        var failOnInsert = false
        var cancelOnInsert = false

        override fun observeAll(): Flow<List<ReminderEntity>> = flowOf(inserted)

        override suspend fun getById(reminderId: String): ReminderEntity? =
            inserted.firstOrNull { it.reminderId == reminderId }

        override suspend fun insert(reminder: ReminderEntity): Long {
            if (cancelOnInsert) throw CancellationException("cancelled")
            if (failOnInsert) throw IllegalStateException("database unavailable")
            inserted += reminder
            return inserted.size.toLong()
        }

        override suspend fun update(reminder: ReminderEntity) {
            inserted.replaceAll {
                if (it.reminderId == reminder.reminderId) reminder else it
            }
        }

        override suspend fun delete(reminder: ReminderEntity) {
            inserted.removeAll { it.reminderId == reminder.reminderId }
        }
    }
}
