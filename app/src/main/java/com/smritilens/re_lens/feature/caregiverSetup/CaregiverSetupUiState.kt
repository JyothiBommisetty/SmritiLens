package com.smritilens.re_lens.feature.caregiverSetup

import com.smritilens.re_lens.core.caregiver.CaregiverContactValidator

data class CaregiverSetupUiState(
    val name: String = "",
    val phone: String = "",
    val isLoading: Boolean = true,
    val isSubmitted: Boolean = false,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val errorMessage: String? = null
) {
    val nameError: Boolean
        get() = isSubmitted && CaregiverContactValidator.validate(name, phone).nameError

    val phoneError: Boolean
        get() = isSubmitted && CaregiverContactValidator.validate(name, phone).phoneError

    val isFormValid: Boolean
        get() = CaregiverContactValidator.validate(name, phone).isValid
}
