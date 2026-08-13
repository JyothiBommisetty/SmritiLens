package com.smritilens.re_lens.core.caregiver

import com.smritilens.re_lens.data.local.entity.PairConfigEntity
import com.smritilens.re_lens.domain.repository.PairConfigRepository
import java.time.LocalDateTime
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/** A validated caregiver contact ready to display. */
data class CaregiverContact(
    val name: String,
    val phone: String?
)

/**
 * Result of persisting a caregiver contact.
 *
 * @property InvalidInput the input failed [CaregiverContactValidator] — nothing
 *   was persisted.
 * @property Failed the repository rejected the write; no platform or exception
 *   details leak through this seam.
 */
sealed interface CaregiverContactSaveResult {
    data class Saved(val contact: CaregiverContact) : CaregiverContactSaveResult
    data object InvalidInput : CaregiverContactSaveResult
    data object Failed : CaregiverContactSaveResult
}

/**
 * Application seam between the caregiver-setup UI and the persisted
 * `pair_configs` row read by the Emergency screen.
 *
 * ## Local configuration only — NOT real pairing
 *
 * This is a local caregiver-contact configuration feature. The existing
 * [PairConfigEntity] schema requires `pairToken`, `patientDeviceId` and
 * `caregiverDeviceId`, so when no row exists this manager creates one using
 * locally generated random UUIDs. Those values are **persistence placeholders
 * only** and do NOT represent an actual paired device: there is no pairing
 * protocol, device discovery, networking or authentication. When a row already
 * exists, the manager updates `caregiverName`/`caregiverPhone` in place and
 * preserves the existing identifiers and `pairedAt`.
 *
 * The manager speaks only through [PairConfigRepository] — never the DAO — and
 * keeps exactly one logical latest caregiver-contact row, which is what the
 * Emergency screen observes via `observeLatest()`.
 */
class CaregiverContactManager @Inject constructor(
    private val pairConfigRepository: PairConfigRepository
) {
    private var idGenerator: () -> String = { UUID.randomUUID().toString() }
    private var now: () -> LocalDateTime = { LocalDateTime.now() }

    /**
     * Test-only constructor that pins [idGenerator] and [now] so generation is
     * deterministic. Production always uses the [@Inject] constructor and the
     * UUID/system-clock defaults above.
     */
    constructor(
        pairConfigRepository: PairConfigRepository,
        idGenerator: () -> String,
        now: () -> LocalDateTime
    ) : this(pairConfigRepository) {
        this.idGenerator = idGenerator
        this.now = now
    }

    /** Returns the currently stored contact, or `null` when none exists. */
    suspend fun load(): CaregiverContact? {
        val entity = pairConfigRepository.observeLatest().first()
        return entity?.let { CaregiverContact(it.caregiverName.orEmpty(), it.caregiverPhone) }
    }

    /**
     * Validates and persists [rawName]/[rawPhone], returning a typed result.
     *
     * Blank names and clearly invalid phones are rejected without touching the
     * repository. On success the stored row is inserted (when none exists) or
     * updated in place (preserving existing identifiers and `pairedAt`).
     *
     * [CancellationException] is always rethrown unchanged; every other
     * repository failure is normalized to [CaregiverContactSaveResult.Failed]
     * so no SQL, stack trace or exception text can reach the UI.
     */
    suspend fun save(rawName: String, rawPhone: String): CaregiverContactSaveResult {
        val validation = CaregiverContactValidator.validate(rawName, rawPhone)
        val name = validation.normalizedName ?: return CaregiverContactSaveResult.InvalidInput
        if (validation.phoneError) return CaregiverContactSaveResult.InvalidInput
        val phone = validation.normalizedPhone

        return try {
            val existing = pairConfigRepository.observeLatest().first()
            if (existing == null) {
                pairConfigRepository.insert(
                    PairConfigEntity(
                        pairToken = idGenerator(),
                        patientDeviceId = idGenerator(),
                        caregiverDeviceId = idGenerator(),
                        pairedAt = now(),
                        caregiverName = name,
                        caregiverPhone = phone
                    )
                )
            } else {
                pairConfigRepository.update(
                    existing.copy(
                        caregiverName = name,
                        caregiverPhone = phone
                    )
                )
            }
            CaregiverContactSaveResult.Saved(CaregiverContact(name, phone))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CaregiverContactSaveResult.Failed
        }
    }
}
