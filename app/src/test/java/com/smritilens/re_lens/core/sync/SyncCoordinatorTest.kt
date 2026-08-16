package com.smritilens.re_lens.core.sync

import com.smritilens.re_lens.core.common.OperationResult
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncCoordinatorTest {

    private val now = LocalDateTime.of(2026, 8, 2, 12, 0)

    private fun coordinator(
        transport: SyncTransport? = null,
        gateway: SyncDataGateway = FakeGateway(),
        statusStore: SyncStatusStore = InMemorySyncStatusStore()
    ): Triple<SyncCoordinator, SyncStatusStore, FakeTransport> {
        val fake = transport as? FakeTransport ?: FakeTransport()
        val provider = object : SyncTransportProvider {
            override fun current(): SyncTransport? = transport
        }
        val coordinator = SyncCoordinator(
            transportProvider = provider,
            dataGateway = gateway,
            payloadBuilder = SyncPayloadBuilder(),
            statusStore = statusStore,
            idGenerator = { "payload-1" },
            now = { now }
        )
        return Triple(coordinator, statusStore, fake)
    }

    @Test
    fun `no transport yields an honest error and never assembles a payload`() = runBlocking {
        val (coordinator, statusStore, fake) = coordinator(transport = null)
        val result = coordinator.synchronize("patient", "caregiver")

        assertTrue(result is OperationResult.Error)
        assertEquals(SyncAvailability.UNAVAILABLE, statusStore.snapshot().availability)
        assertEquals(0, fake.sentPayloads.size)
    }

    @Test
    fun `delivered transport records success and returns a result`() = runBlocking {
        val transport = FakeTransport(
            result = TransportResult.Delivered(payloadId = "payload-1", receivedAt = now)
        )
        val (coordinator, statusStore, _) = coordinator(transport = transport)

        val result = coordinator.synchronize("patient", "caregiver")

        assertTrue(result is OperationResult.Success)
        val success = result as OperationResult.Success
        assertEquals(1, success.data.itemsSynced)
        assertEquals(now, success.data.lastSyncedAt)
        assertEquals(SyncAvailability.AVAILABLE, statusStore.snapshot().availability)
    }

    @Test
    fun `rejected transport yields an error and marks sync unavailable`() = runBlocking {
        val transport = FakeTransport(result = TransportResult.Rejected("device offline"))
        val (coordinator, statusStore, _) = coordinator(transport = transport)

        val result = coordinator.synchronize("patient", "caregiver")

        assertTrue(result is OperationResult.Error)
        assertEquals(SyncAvailability.UNAVAILABLE, statusStore.snapshot().availability)
    }

    @Test
    fun `failing gateway surfaces an error`() = runBlocking {
        val gateway = object : SyncDataGateway {
            override suspend fun snapshot(): SyncSnapshot =
                throw IllegalStateException("boom")
        }
        val transport = FakeTransport()
        val (coordinator, statusStore, _) = coordinator(transport = transport, gateway = gateway)

        val result = coordinator.synchronize("patient", "caregiver")

        assertTrue(result is OperationResult.Error)
        assertEquals(SyncAvailability.UNAVAILABLE, statusStore.snapshot().availability)
    }

    private class FakeGateway : SyncDataGateway {
        override suspend fun snapshot(): SyncSnapshot = SyncSnapshot(
            memories = listOf(
                SyncItem.Memory("m-1", "One memory", emptyList(), LocalDateTime.now())
            )
        )
    }

    private class FakeTransport(
        val result: TransportResult = TransportResult.Delivered("payload-1", LocalDateTime.now())
    ) : SyncTransport {
        val sentPayloads = mutableListOf<SyncPayload>()

        override suspend fun send(payload: SyncPayload): TransportResult {
            sentPayloads.add(payload)
            return result
        }
    }
}
