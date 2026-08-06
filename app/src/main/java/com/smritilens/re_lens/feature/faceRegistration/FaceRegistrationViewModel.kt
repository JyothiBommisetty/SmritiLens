package com.smritilens.re_lens.feature.faceRegistration

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@HiltViewModel
class FaceRegistrationViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val personId: String = savedStateHandle[KEY_PERSON_ID] ?: ""
    private val personName: String = savedStateHandle[KEY_PERSON_NAME] ?: ""

    private val _uiState = MutableStateFlow<FaceRegistrationUiState>(
        FaceRegistrationUiState.Capture(
            personId = personId,
            personName = personName,
            currentStep = FaceCaptureStep.ALL.first(),
            stepNumber = 1,
            totalSteps = FaceCaptureStep.ALL.size,
            progress = CaptureProgress(
                completedSteps = 0,
                totalSteps = FaceCaptureStep.ALL.size
            )
        )
    )
    val uiState: StateFlow<FaceRegistrationUiState> = _uiState.asStateFlow()

    fun onNext() {
        _uiState.update { state ->
            if (state !is FaceRegistrationUiState.Capture) return@update state
            if (state.stepNumber >= state.totalSteps) {
                FaceRegistrationUiState.Preview(
                    personName = state.personName,
                    capturedSteps = FaceCaptureStep.ALL,
                    progress = CaptureProgress(
                        completedSteps = state.totalSteps,
                        totalSteps = state.totalSteps
                    )
                )
            } else {
                val nextNumber = state.stepNumber + 1
                state.copy(
                    currentStep = FaceCaptureStep.ALL[nextNumber - 1],
                    stepNumber = nextNumber,
                    progress = CaptureProgress(
                        completedSteps = state.progress.completedSteps + 1,
                        totalSteps = state.totalSteps
                    )
                )
            }
        }
    }

    fun onBack() {
        _uiState.update { state ->
            if (state !is FaceRegistrationUiState.Capture || state.stepNumber <= 1) {
                return@update state
            }
            val previousNumber = state.stepNumber - 1
            state.copy(
                currentStep = FaceCaptureStep.ALL[previousNumber - 1],
                stepNumber = previousNumber,
                progress = CaptureProgress(
                    completedSteps = previousNumber - 1,
                    totalSteps = state.totalSteps
                )
            )
        }
    }

    fun onRetake() {
        _uiState.value = FaceRegistrationUiState.Capture(
            personId = personId,
            personName = personName,
            currentStep = FaceCaptureStep.ALL.first(),
            stepNumber = 1,
            totalSteps = FaceCaptureStep.ALL.size,
            progress = CaptureProgress(
                completedSteps = 0,
                totalSteps = FaceCaptureStep.ALL.size
            )
        )
    }

    private companion object {
        const val KEY_PERSON_NAME = "personName"
        const val KEY_PERSON_ID = "personId"
    }
}
