package com.smritilens.re_lens.feature.onboarding

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.smritilens.re_lens.navigation.OnboardingRoute

fun NavGraphBuilder.onboardingDestination(
    onBack: () -> Unit,
    onGetStarted: (fromSplash: Boolean) -> Unit
) {
    composable<OnboardingRoute> {
        val fromSplash = it.toRoute<OnboardingRoute>().fromSplash
        OnboardingScreen(
            onBack = onBack,
            onGetStarted = { onGetStarted(fromSplash) }
        )
    }
}
