package com.smritilens.re_lens.core.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class OnboardingRoutingTest {

    @Test
    fun `first launch routes to onboarding`() {
        assertEquals(
            SplashDestination.Onboarding,
            OnboardingRouting.splashRoute(hasCompletedOnboarding = false)
        )
    }

    @Test
    fun `returning user routes to home`() {
        assertEquals(
            SplashDestination.Home,
            OnboardingRouting.splashRoute(hasCompletedOnboarding = true)
        )
    }

    @Test
    fun `routing is total and never returns a third state`() {
        val outcomes = listOf(false, true)
            .map(OnboardingRouting::splashRoute)
            .toSet()
        assertEquals(
            setOf(SplashDestination.Home, SplashDestination.Onboarding),
            outcomes
        )
    }
}
