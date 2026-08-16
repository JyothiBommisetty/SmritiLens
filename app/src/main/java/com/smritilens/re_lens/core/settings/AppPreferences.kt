package com.smritilens.re_lens.core.settings

import kotlinx.coroutines.flow.Flow

/**
 * Application preference surface consumed by feature ViewModels.
 *
 * Implementations persist to platform storage; the interface itself is pure
 * so consumers and the routing logic can be reasoned about without Android
 * dependencies.
 */
interface AppPreferences {

    /** Whether the onboarding flow has been completed at least once. */
    val onboardingCompleted: Flow<Boolean>

    suspend fun setOnboardingCompleted(completed: Boolean)
}
