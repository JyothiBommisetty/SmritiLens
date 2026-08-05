package com.smritilens.re_lens.feature.conversation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.smritilens.re_lens.core.ui.components.AppScaffold

@Composable
fun ConversationScreen(onBack: () -> Unit) {
    AppScaffold(title = "Conversation", onBack = onBack) {
        Text(text = "Conversation Screen")
    }
}
