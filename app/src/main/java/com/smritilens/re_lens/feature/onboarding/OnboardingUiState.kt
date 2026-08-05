package com.smritilens.re_lens.feature.onboarding

sealed interface OnboardingUiState {
    data object Ready : OnboardingUiState
}
