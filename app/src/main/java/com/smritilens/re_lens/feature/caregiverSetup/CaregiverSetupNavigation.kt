package com.smritilens.re_lens.feature.caregiverSetup

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.CaregiverSetupRoute

fun NavGraphBuilder.caregiverSetupDestination(
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    composable<CaregiverSetupRoute> {
        CaregiverSetupScreen(onBack = onBack, onSaved = onSaved)
    }
}
