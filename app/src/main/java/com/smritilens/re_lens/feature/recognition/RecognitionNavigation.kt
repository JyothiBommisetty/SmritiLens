package com.smritilens.re_lens.feature.recognition

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.RecognitionRoute

fun NavGraphBuilder.recognitionDestination(
    onBack: () -> Unit,
    onStartConversation: (String) -> Unit
) {
    composable<RecognitionRoute> {
        RecognitionScreen(
            onBack = onBack,
            onStartConversation = onStartConversation
        )
    }
}
