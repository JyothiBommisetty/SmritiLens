package com.smritilens.re_lens.feature.conversation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.feature.conversation.session.ConversationCaptureScreen
import com.smritilens.re_lens.navigation.ConversationRoute

fun NavGraphBuilder.conversationDestination(onBack: () -> Unit) {
    composable<ConversationRoute> {
        ConversationCaptureScreen(onBack = onBack)
    }
}
