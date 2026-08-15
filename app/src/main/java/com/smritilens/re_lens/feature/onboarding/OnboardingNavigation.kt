package com.smritilens.re_lens.feature.onboarding

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.OnboardingRoute

fun NavGraphBuilder.onboardingDestination(
    onBack: () -> Unit,
    onGetStarted: () -> Unit
) {
    composable<OnboardingRoute> {
        OnboardingScreen(
            onBack = onBack,
            onGetStarted = onGetStarted
        )
    }
}
