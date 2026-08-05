package com.smritilens.re_lens.feature.people

sealed interface PeopleUiState {
    data object Ready : PeopleUiState
}
