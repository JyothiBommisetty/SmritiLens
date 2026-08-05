package com.smritilens.re_lens.feature.emergency

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.EmergencyRoute

fun NavGraphBuilder.emergencyDestination(onBack: () -> Unit) {
    composable<EmergencyRoute> {
        EmergencyScreen(onBack = onBack)
    }
}
