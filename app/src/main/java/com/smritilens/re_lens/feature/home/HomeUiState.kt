package com.smritilens.re_lens.feature.home

sealed interface HomeUiState {
    data object Ready : HomeUiState
}
