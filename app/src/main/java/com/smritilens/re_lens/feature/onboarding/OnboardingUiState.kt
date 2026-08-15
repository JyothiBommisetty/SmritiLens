package com.smritilens.re_lens.feature.onboarding

/**
 * Display-safe state for the Onboarding (first-run tour) screen.
 *
 * The content is a pure, static model so the screen renders only typed data
 * and the copy is unit-testable. Nothing here is persisted; Onboarding is a
 * one-shot explainer reached from the Home dashboard.
 */
sealed interface OnboardingUiState {

    data class Content(
        val introTitle: String,
        val introBody: String,
        val items: List<OnboardingItem>,
        val privacyNote: String
    ) : OnboardingUiState {
        companion object {
            fun default(): Content = Content(
                introTitle = "Welcome to SmritiLens",
                introBody = "SmritiLens helps you stay connected to the people and moments you care about, right on this device.",
                items = listOf(
                    OnboardingItem(
                        title = "Who Is This?",
                        description = "Hold the phone toward someone and SmritiLens shows you who they are."
                    ),
                    OnboardingItem(
                        title = "Remember moments",
                        description = "Have short conversations and SmritiLens keeps a searchable memory of them."
                    ),
                    OnboardingItem(
                        title = "Get help fast",
                        description = "A caregiver contact and emergency actions are one tap away."
                    )
                ),
                privacyNote = "Everything stays on this device. No account, no internet, no data leaves your phone."
            )
        }
    }
}

/** One explainer card shown during Onboarding. */
data class OnboardingItem(
    val title: String,
    val description: String
)
