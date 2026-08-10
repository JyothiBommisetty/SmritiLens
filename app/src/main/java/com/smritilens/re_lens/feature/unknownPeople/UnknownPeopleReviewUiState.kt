package com.smritilens.re_lens.feature.unknownPeople

import com.smritilens.re_lens.core.model.CaregiverStatus

sealed interface UnknownPeopleReviewUiState {
    data object Loading : UnknownPeopleReviewUiState

    data object Empty : UnknownPeopleReviewUiState

    data class Ready(
        val people: List<UnknownPersonItem>,
        val approved: List<UnknownPersonItem> = emptyList()
    ) : UnknownPeopleReviewUiState

    data class Error(
        val message: String
    ) : UnknownPeopleReviewUiState

    /**
     * Display-safe summary of one unknown person. Contains no embedding, no
     * repository reference and no raw persistence details.
     */
    data class UnknownPersonItem(
        val id: String,
        val displayName: String,
        val confidenceText: String,
        val createdDateText: String,
        val caregiverLabel: String?,
        val caregiverRelationship: String?,
        val status: CaregiverStatus,
        val snapshotPath: String?
    )
}
