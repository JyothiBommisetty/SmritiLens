package com.smritilens.re_lens.core.settings

/**
 * Pure first-launch decision for the Splash screen.
 *
 * Keeping the decision free of Android/UI types makes the first-launch rule
 * unit-testable on the JVM: a user who has not completed onboarding is routed
 * to onboarding; everyone else goes straight to Home.
 */
sealed interface SplashDestination {
    data object Home : SplashDestination
    data object Onboarding : SplashDestination
}

object OnboardingRouting {

    fun splashRoute(hasCompletedOnboarding: Boolean): SplashDestination =
        if (hasCompletedOnboarding) SplashDestination.Home
        else SplashDestination.Onboarding
}
