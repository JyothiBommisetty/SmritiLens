package com.smritilens.re_lens.feature.people

sealed interface PeopleUiState {
    data object Loading : PeopleUiState

    data class Content(val people: List<Person>) : PeopleUiState
}
