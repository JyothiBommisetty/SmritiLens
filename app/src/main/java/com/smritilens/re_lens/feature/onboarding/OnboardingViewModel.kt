package com.smritilens.re_lens.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.smritilens.re_lens.core.settings.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val appPreferences: AppPreferences
) : ViewModel() {

    private val _uiState =
        MutableStateFlow<OnboardingUiState>(OnboardingUiState.Content.default())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val _completionSuccess = MutableStateFlow<Boolean?>(null)
    val completionSuccess: StateFlow<Boolean?> = _completionSuccess.asStateFlow()

    fun complete() {
        viewModelScope.launch {
            try {
                appPreferences.setOnboardingCompleted(true)
                _completionSuccess.value = true
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _completionSuccess.value = false
            }
        }
    }

    fun clearCompletionResult() {
        _completionSuccess.value = null
    }
}
