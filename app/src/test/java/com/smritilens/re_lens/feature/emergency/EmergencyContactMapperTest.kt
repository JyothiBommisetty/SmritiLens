package com.smritilens.re_lens.feature.emergency

import com.smritilens.re_lens.data.local.entity.PairConfigEntity
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmergencyContactMapperTest {

    @Test
    fun nullConfig_returnsNoContact() {
        assertNull(EmergencyContactMapper.toContact(null))
    }

    @Test
    fun blankNameAndBlankPhone_returnsNoContact() {
        val contact = EmergencyContactMapper.toContact(
            pairConfig(caregiverName = "   ", caregiverPhone = "  ")
        )

        assertNull(contact)
    }

    @Test
    fun phoneOnly_usesCaregiverFallbackName() {
        val contact = EmergencyContactMapper.toContact(
            pairConfig(caregiverName = null, caregiverPhone = "555-1212")
        )

        assertEquals(EmergencyContact("Caregiver", "555-1212"), contact)
    }

    @Test
    fun nameOnly_hasNoPhone() {
        val contact = EmergencyContactMapper.toContact(
            pairConfig(caregiverName = "Maya", caregiverPhone = null)
        )

        assertEquals(EmergencyContact("Maya", null), contact)
    }

    @Test
    fun nameAndPhone_areMapped() {
        val contact = EmergencyContactMapper.toContact(
            pairConfig(caregiverName = "Maya", caregiverPhone = "555-1212")
        )

        assertEquals(EmergencyContact("Maya", "555-1212"), contact)
    }

    @Test
    fun nameAndPhone_areTrimmed() {
        val contact = EmergencyContactMapper.toContact(
            pairConfig(caregiverName = "  Maya  ", caregiverPhone = "  555-1212  ")
        )

        assertEquals(EmergencyContact("Maya", "555-1212"), contact)
    }

    private fun pairConfig(
        caregiverName: String?,
        caregiverPhone: String?
    ): PairConfigEntity = PairConfigEntity(
        pairToken = "pair-1",
        patientDeviceId = "patient-device",
        caregiverDeviceId = "caregiver-device",
        pairedAt = LocalDateTime.of(2026, 8, 12, 10, 0),
        caregiverName = caregiverName,
        caregiverPhone = caregiverPhone
    )
}
