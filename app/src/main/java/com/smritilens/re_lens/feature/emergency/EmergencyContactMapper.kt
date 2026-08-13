package com.smritilens.re_lens.feature.emergency

import com.smritilens.re_lens.data.local.entity.PairConfigEntity

/**
 * Pure boundary from pairing persistence to the emergency screen's display
 * contact. No writes, no phone actions, and no platform behavior.
 */
internal object EmergencyContactMapper {

    fun toContact(config: PairConfigEntity?): EmergencyContact? {
        if (config == null) return null
        val name = config.caregiverName?.trim().orEmpty()
        val phone = config.caregiverPhone?.trim().orEmpty()
        if (name.isBlank() && phone.isBlank()) return null
        return EmergencyContact(
            caregiverName = name.ifBlank { DEFAULT_CAREGIVER_NAME },
            caregiverPhone = phone.ifBlank { null }
        )
    }

    private const val DEFAULT_CAREGIVER_NAME = "Caregiver"
}
