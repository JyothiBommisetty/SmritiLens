package com.smritilens.re_lens.feature.splash

sealed interface SplashUiState {
    data object Ready : SplashUiState
    data object NavigateToHome : SplashUiState
    data object NavigateToOnboarding : SplashUiState
}
