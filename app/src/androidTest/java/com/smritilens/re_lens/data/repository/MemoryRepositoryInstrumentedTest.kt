package com.smritilens.re_lens.data.repository

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.smritilens.re_lens.core.memory.builder.MemoryDraft
import com.smritilens.re_lens.core.model.SourceType
import com.smritilens.re_lens.data.local.database.MemoryAssistantDatabase
import com.smritilens.re_lens.data.local.entity.PersonEntity
import com.smritilens.re_lens.data.mapper.MemoryMapper
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented repository tests that exercise the full persistence boundary:
 *
 * ```
 * MemoryDraft ──► MemoryMapper ──► MemoryRepositoryImpl ──► MemoryDao ──► Room
 * ```
 *
 * Uses an in-memory Room database (no schema change, no migration). All DAO
 * calls stay suspend/Flow based and run off the main thread.
 */
@RunWith(AndroidJUnit4::class)
class MemoryRepositoryInstrumentedTest {

    private lateinit var database: MemoryAssistantDatabase
    private lateinit var repository: MemoryRepositoryImpl

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            MemoryAssistantDatabase::class.java
        ).build()
        repository = MemoryRepositoryImpl(database.memoryDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun draft(
        memoryId: String = "memory-1",
        personId: String? = null,
        title: String = "Trip to the beach",
        summary: String = "We spent the afternoon at the beach with the family.",
        keywords: List<String> = listOf("beach", "family"),
        dateTime: LocalDateTime = LocalDateTime.of(2025, 3, 4, 10, 30),
        location: String? = null,
        importanceScore: Float = 0.8f,
        sourceType: SourceType = SourceType.CONVERSATION,
        isPendingReview: Boolean = personId == null,
        isPositiveMemory: Boolean? = true
    ): MemoryDraft = MemoryDraft(
        memoryId = memoryId,
        personId = personId,
        title = title,
        summary = summary,
        keywords = keywords,
        dateTime = dateTime,
        location = location,
        importanceScore = importanceScore,
        sourceType = sourceType,
        isPendingReview = isPendingReview,
        isPositiveMemory = isPositiveMemory
    )

    private fun person(personId: String = "person-1") = PersonEntity(
        personId = personId,
        name = "Alice",
        relationship = "Daughter",
        notes = null,
        snapshotPath = null,
        highestConfidenceScore = null,
        isApprovedByCaregiver = false,
        createdAt = LocalDateTime.of(2025, 1, 1, 9, 0),
        updatedAt = LocalDateTime.of(2025, 1, 1, 9, 0)
    )

    private fun insertPerson(personId: String) {
        runBlocking { database.personDao().insert(person(personId)) }
    }

    @Test
    fun insertDraft_persistsRow() = runBlocking {
        val insertedRowId = repository.insert(MemoryMapper.toEntity(draft()))

        assertTrue(insertedRowId > 0)
        assertNotNull(repository.getById("memory-1"))
    }

    @Test
    fun retrieveInsertedMemory_returnsMatchingEntity() = runBlocking {
        val original = draft()
        repository.insert(MemoryMapper.toEntity(original))

        val stored = repository.getById(original.memoryId)

        assertNotNull(stored)
        assertEquals(MemoryMapper.toEntity(original), stored)
    }

    @Test
    fun updateMemory_reflectsChanges() = runBlocking {
        repository.insert(MemoryMapper.toEntity(draft()))

        val stored = repository.getById("memory-1")!!
        val updated = stored.copy(
            summary = "Updated summary.",
            personId = null,
            importanceScore = 0.2f
        )
        repository.update(updated)

        val reloaded = repository.getById("memory-1")!!
        assertEquals("Updated summary.", reloaded.summary)
        assertNull(reloaded.personId)
        assertEquals(0.2f, reloaded.importanceScore!!, 0f)
    }

    @Test
    fun deleteMemory_removesRow() = runBlocking {
        repository.insert(MemoryMapper.toEntity(draft()))

        val stored = repository.getById("memory-1")!!
        repository.delete(stored)

        assertNull(repository.getById("memory-1"))
    }

    @Test
    fun observeAll_emitsInsertedMemory() = runBlocking {
        val empty = repository.observeAll().first()
        assertTrue(empty.isEmpty())

        repository.insert(MemoryMapper.toEntity(draft()))

        val populated = repository.observeAll().first()
        assertEquals(1, populated.size)
        assertEquals("memory-1", populated.first().memoryId)
    }

    @Test
    fun observeByPersonId_emitsOnlyMatchingMemories() = runBlocking {
        insertPerson("person-1")
        repository.insert(MemoryMapper.toEntity(draft(memoryId = "memory-1", personId = "person-1")))
        repository.insert(MemoryMapper.toEntity(draft(memoryId = "memory-2", personId = null)))

        val forPerson = repository.observeByPersonId("person-1").first()

        assertEquals(1, forPerson.size)
        assertEquals("memory-1", forPerson.single().memoryId)
    }

    @Test
    fun roundTrip_preservesPersonId() = runBlocking {
        insertPerson("person-1")
        val original = draft(personId = "person-1")

        repository.insert(MemoryMapper.toEntity(original))

        val stored = repository.getById(original.memoryId)!!
        assertEquals("person-1", stored.personId)
        assertEquals(original.personId, MemoryMapper.toDraft(stored).personId)
    }

    @Test
    fun roundTrip_preservesKeywords() = runBlocking {
        val original = draft(keywords = listOf("beach", "family", "sunset"))

        repository.insert(MemoryMapper.toEntity(original))

        val stored = repository.getById(original.memoryId)!!
        assertEquals(listOf("beach", "family", "sunset"), stored.keywords)
        assertEquals(original.keywords, MemoryMapper.toDraft(stored).keywords)
    }

    @Test
    fun roundTrip_preservesSourceType() = runBlocking {
        val original = draft(sourceType = SourceType.CONVERSATION)

        repository.insert(MemoryMapper.toEntity(original))

        val stored = repository.getById(original.memoryId)!!
        assertEquals(SourceType.CONVERSATION, stored.sourceType)
        assertEquals(original.sourceType, MemoryMapper.toDraft(stored).sourceType)
    }

    @Test
    fun roundTrip_preservesPendingReview() = runBlocking {
        val original = draft(personId = null, isPendingReview = true)

        repository.insert(MemoryMapper.toEntity(original))

        val stored = repository.getById(original.memoryId)!!
        assertTrue(stored.isPendingReview)
        assertTrue(MemoryMapper.toDraft(stored).isPendingReview)
    }

    @Test
    fun roundTrip_preservesPositiveMemory() = runBlocking {
        val original = draft(isPositiveMemory = true)

        repository.insert(MemoryMapper.toEntity(original))

        val stored = repository.getById(original.memoryId)!!
        assertEquals(true, stored.isPositiveMemory)
        assertEquals(original.isPositiveMemory, MemoryMapper.toDraft(stored).isPositiveMemory)
    }

    @Test
    fun roundTrip_preservesDateTime() = runBlocking {
        val dateTime = LocalDateTime.of(2025, 12, 31, 23, 59)
        val original = draft(dateTime = dateTime)

        repository.insert(MemoryMapper.toEntity(original))

        val stored = repository.getById(original.memoryId)!!
        assertEquals(dateTime, stored.dateTime)
        assertEquals(dateTime, MemoryMapper.toDraft(stored).dateTime)
    }

    @Test
    fun insertWithUnknownPerson_persistenceFailurePropagates() = runBlocking {
        val orphan = MemoryMapper.toEntity(draft(memoryId = "memory-orphan", personId = "missing-person"))

        try {
            repository.insert(orphan)
            fail("Expected the FK CASCADE constraint to reject the orphan personId")
        } catch (expected: SQLiteConstraintException) {
            // Persistence failures propagate unchanged (existing repository convention).
        }

        assertNull(repository.getById("memory-orphan"))
    }

    @Test
    fun emptyDatabase_observeAllEmptyAndGetByIdNull() = runBlocking {
        val all = repository.observeAll().first()
        assertTrue(all.isEmpty())

        val byId = repository.getById("does-not-exist")
        assertNull(byId)
    }
}
