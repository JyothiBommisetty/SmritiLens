package com.smritilens.re_lens.feature.onboarding

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Exposes the static Onboarding content. There is no mutable state or side
 * effect here, so this ViewModel is intentionally logic-free; the content
 * model itself is unit-tested in [com.smritilens.re_lens.feature.onboarding.
 * OnboardingContentTest].
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor() : ViewModel() {

    private val _uiState =
        MutableStateFlow<OnboardingUiState>(OnboardingUiState.Content.default())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()
}
