package com.smritilens.re_lens.feature.home

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.HomeRoute

fun NavGraphBuilder.homeDestination(
    onNavigateToOnboarding: () -> Unit,
    onNavigateToPeople: () -> Unit,
    onNavigateToCamera: () -> Unit,
    onNavigateToConversation: () -> Unit,
    onNavigateToMemory: () -> Unit,
    onNavigateToReminders: () -> Unit,
    onNavigateToEmergency: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    composable<HomeRoute> {
        HomeScreen(
            onNavigateToOnboarding = onNavigateToOnboarding,
            onNavigateToPeople = onNavigateToPeople,
            onNavigateToCamera = onNavigateToCamera,
            onNavigateToConversation = onNavigateToConversation,
            onNavigateToMemory = onNavigateToMemory,
            onNavigateToReminders = onNavigateToReminders,
            onNavigateToEmergency = onNavigateToEmergency,
            onNavigateToSettings = onNavigateToSettings
        )
    }
}
