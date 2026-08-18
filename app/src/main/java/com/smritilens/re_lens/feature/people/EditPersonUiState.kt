package com.smritilens.re_lens.feature.people

data class EditPersonUiState(
    val personId: String = "",
    val name: String = "",
    val relationship: String = "",
    val notes: String = "",
    val isSubmitted: Boolean = false,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
    val errorMessage: String? = null
) {
    val nameError: Boolean
        get() = isSubmitted && name.isBlank()

    val relationshipError: Boolean
        get() = isSubmitted && relationship.isBlank()

    val isFormValid: Boolean
        get() = name.isNotBlank() && relationship.isNotBlank()
}
