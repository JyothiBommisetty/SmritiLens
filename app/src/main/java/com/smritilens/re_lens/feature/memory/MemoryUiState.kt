package com.smritilens.re_lens.feature.memory

sealed interface MemoryUiState {
    data object Ready : MemoryUiState
}
