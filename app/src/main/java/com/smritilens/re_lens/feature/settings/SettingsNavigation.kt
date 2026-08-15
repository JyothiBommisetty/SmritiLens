package com.smritilens.re_lens.feature.settings

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.SettingsRoute

fun NavGraphBuilder.settingsDestination(
    onBack: () -> Unit,
    onNavigateToCaregiverSetup: () -> Unit,
    onNavigateToStorage: () -> Unit
) {
    composable<SettingsRoute> {
        SettingsScreen(
            onBack = onBack,
            onNavigateToCaregiverSetup = onNavigateToCaregiverSetup,
            onNavigateToStorage = onNavigateToStorage
        )
    }
}
