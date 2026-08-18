package com.smritilens.re_lens.feature.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.common.Constants
import com.smritilens.re_lens.core.settings.AppPreferences
import com.smritilens.re_lens.core.settings.OnboardingRouting
import com.smritilens.re_lens.core.settings.SplashDestination
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val appPreferences: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow<SplashUiState>(SplashUiState.Ready)
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            delay(Constants.SPLASH_DURATION_MS)
            try {
                val completed = appPreferences.onboardingCompleted.first()
                _uiState.value = when (OnboardingRouting.splashRoute(completed)) {
                    SplashDestination.Home -> SplashUiState.NavigateToHome
                    SplashDestination.Onboarding -> SplashUiState.NavigateToOnboarding
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _uiState.value = SplashUiState.NavigateToHome
            }
        }
    }
}
