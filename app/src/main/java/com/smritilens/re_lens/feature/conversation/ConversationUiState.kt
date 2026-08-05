package com.smritilens.re_lens.feature.conversation

sealed interface ConversationUiState {
    data object Ready : ConversationUiState
}
