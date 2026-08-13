package com.smritilens.re_lens.core.caregiver

import com.smritilens.re_lens.data.local.entity.PairConfigEntity
import com.smritilens.re_lens.domain.repository.PairConfigRepository
import java.time.LocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM tests for [CaregiverContactManager] against a recording fake
 * [PairConfigRepository]. No mocking framework, no Room, no DAO.
 */
class CaregiverContactManagerTest {

    private val fixedTime = LocalDateTime.of(2026, 8, 12, 10, 0)

    @Test
    fun noExistingConfig_insertsNewRow() = runBlocking {
        val repo = FakePairConfigRepository()
        val manager = CaregiverContactManager(repo)

        val result = manager.save("Maya", "555-1212")

        assertTrue(result is CaregiverContactSaveResult.Saved)
        assertEquals(1, repo.inserted.size)
        assertEquals(0, repo.updated.size)
    }

    @Test
    fun noExistingConfig_generatesRequiredSchemaIdentifiers() = runBlocking {
        val repo = FakePairConfigRepository()
        val manager = CaregiverContactManager(repo)

        manager.save("Maya", "555-1212")

        val entity = repo.inserted.single()
        assertTrue(entity.pairToken.isNotBlank())
        assertTrue(entity.patientDeviceId.isNotBlank())
        assertTrue(entity.caregiverDeviceId.isNotBlank())
    }

    @Test
    fun existingConfig_updatesInPlaceNotDuplicates() = runBlocking {
        val repo = FakePairConfigRepository(existing())
        val manager = CaregiverContactManager(repo)

        val result = manager.save("Maya", "555-1212")

        assertTrue(result is CaregiverContactSaveResult.Saved)
        assertEquals(0, repo.inserted.size)
        assertEquals(1, repo.updated.size)
    }

    @Test
    fun existingConfig_preservesTokenAndDeviceIdsAndPairedAt() = runBlocking {
        val existing = existing()
        val repo = FakePairConfigRepository(existing)
        val manager = CaregiverContactManager(repo)

        manager.save("Maya", "555-1212")

        val updated = repo.updated.single()
        assertEquals(existing.pairToken, updated.pairToken)
        assertEquals(existing.patientDeviceId, updated.patientDeviceId)
        assertEquals(existing.caregiverDeviceId, updated.caregiverDeviceId)
        assertEquals(existing.pairedAt, updated.pairedAt)
    }

    @Test
    fun save_persistsNormalizedNameAndPhone() = runBlocking {
        val repo = FakePairConfigRepository()
        val manager = CaregiverContactManager(repo)

        val result = manager.save("  Maya   Devi  ", " +1 (555) 555-0123 ")

        val saved = (result as CaregiverContactSaveResult.Saved).contact
        assertEquals("Maya Devi", saved.name)
        assertEquals("+15555550123", saved.phone)

        val entity = repo.inserted.single()
        assertEquals("Maya Devi", entity.caregiverName)
        assertEquals("+15555550123", entity.caregiverPhone)
    }

    @Test
    fun save_blankPhone_storesNull() = runBlocking {
        val repo = FakePairConfigRepository()
        val manager = CaregiverContactManager(repo)

        val result = manager.save("Maya", "   ")

        val saved = (result as CaregiverContactSaveResult.Saved).contact
        assertNull(saved.phone)
        assertNull(repo.inserted.single().caregiverPhone)
    }

    @Test
    fun save_blankName_isRejectedWithoutPersisting() = runBlocking {
        val repo = FakePairConfigRepository(existing())
        val manager = CaregiverContactManager(repo)

        val result = manager.save("   ", "555-1212")

        assertSame(CaregiverContactSaveResult.InvalidInput, result)
        assertEquals(0, repo.inserted.size)
        assertEquals(0, repo.updated.size)
    }

    @Test
    fun save_invalidPhone_isRejectedWithoutPersisting() = runBlocking {
        val repo = FakePairConfigRepository(existing())
        val manager = CaregiverContactManager(repo)

        val result = manager.save("Maya", "abc")

        assertSame(CaregiverContactSaveResult.InvalidInput, result)
        assertEquals(0, repo.inserted.size)
        assertEquals(0, repo.updated.size)
    }

    @Test
    fun save_repositoryInsertFailure_returnsFailed() = runBlocking {
        val repo = FakePairConfigRepository().apply { failInsert = true }
        val manager = CaregiverContactManager(repo)

        val result = manager.save("Maya", "555-1212")

        assertSame(CaregiverContactSaveResult.Failed, result)
    }

    @Test
    fun save_repositoryUpdateFailure_returnsFailed() = runBlocking {
        val repo = FakePairConfigRepository(existing()).apply { failUpdate = true }
        val manager = CaregiverContactManager(repo)

        val result = manager.save("Maya", "555-1212")

        assertSame(CaregiverContactSaveResult.Failed, result)
    }

    @Test
    fun save_cancellation_propagatesUnchanged() {
        val repo = FakePairConfigRepository().apply { throwCancellation = true }
        val manager = CaregiverContactManager(repo)

        assertThrows(CancellationException::class.java) {
            runBlocking { manager.save("Maya", "555-1212") }
        }
    }

    @Test
    fun save_usesDeterministicGeneratedValuesWhenProvided() = runBlocking {
        val repo = FakePairConfigRepository()
        val manager = CaregiverContactManager(
            repo,
            idGenerator = { "fixed-id" },
            now = { fixedTime }
        )

        manager.save("Maya", "555-1212")

        val entity = repo.inserted.single()
        assertEquals("fixed-id", entity.pairToken)
        assertEquals("fixed-id", entity.patientDeviceId)
        assertEquals("fixed-id", entity.caregiverDeviceId)
        assertEquals(fixedTime, entity.pairedAt)
    }

    @Test
    fun load_returnsStoredContactWhenPresent() = runBlocking {
        val repo = FakePairConfigRepository(existing(caregiverName = "Maya", caregiverPhone = "555-1212"))
        val manager = CaregiverContactManager(repo)

        val contact = manager.load()

        assertEquals(CaregiverContact("Maya", "555-1212"), contact)
    }

    @Test
    fun load_returnsNullWhenNoConfigExists() = runBlocking {
        val manager = CaregiverContactManager(FakePairConfigRepository())

        assertNull(manager.load())
    }

    private fun existing(
        caregiverName: String? = null,
        caregiverPhone: String? = null
    ): PairConfigEntity = PairConfigEntity(
        pairToken = "pair-token-1",
        patientDeviceId = "patient-device-1",
        caregiverDeviceId = "caregiver-device-1",
        pairedAt = fixedTime,
        caregiverName = caregiverName,
        caregiverPhone = caregiverPhone
    )

    private class FakePairConfigRepository(
        initial: PairConfigEntity? = null
    ) : PairConfigRepository {

        var latest: PairConfigEntity? = initial
            private set
        val inserted = mutableListOf<PairConfigEntity>()
        val updated = mutableListOf<PairConfigEntity>()
        var failInsert = false
        var failUpdate = false
        var throwCancellation = false

        private val latestFlow = MutableStateFlow(initial)

        override fun observeLatest(): Flow<PairConfigEntity?> = latestFlow

        override suspend fun getById(pairToken: String): PairConfigEntity? =
            latest?.takeIf { it.pairToken == pairToken }

        override suspend fun insert(config: PairConfigEntity): Long {
            if (throwCancellation) throw CancellationException("cancel")
            if (failInsert) throw RuntimeException("insert failed")
            inserted += config
            latest = config
            latestFlow.value = config
            return 1L
        }

        override suspend fun update(config: PairConfigEntity) {
            if (throwCancellation) throw CancellationException("cancel")
            if (failUpdate) throw RuntimeException("update failed")
            updated += config
            latest = config
            latestFlow.value = config
        }

        override suspend fun delete(config: PairConfigEntity) {
            latest = null
            latestFlow.value = null
        }
    }
}
