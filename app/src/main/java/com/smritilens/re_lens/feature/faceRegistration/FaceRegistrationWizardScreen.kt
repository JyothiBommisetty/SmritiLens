package com.smritilens.re_lens.feature.faceRegistration

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun FaceRegistrationWizardScreen(
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onCapture: (personId: String, step: FaceCaptureStep) -> Unit
) {
    val viewModel: FaceRegistrationViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()
    val completedAngles by viewModel.completedAngles.collectAsState()

    when (val state = uiState) {
        is FaceRegistrationUiState.Capture -> CaptureStep(
            personName = state.personName,
            step = state.currentStep,
            stepNumber = state.stepNumber,
            totalSteps = state.totalSteps,
            progress = state.progress,
            currentStepCaptured = completedAngles.any { it.name == state.currentStep.name },
            onExit = onBack,
            onBack = {
                if (state.stepNumber == 1) {
                    onBack()
                } else {
                    viewModel.onBack()
                }
            },
            onNext = viewModel::onNext,
            onCapture = { onCapture(state.personId, state.currentStep) }
        )

        is FaceRegistrationUiState.Preview -> FaceRegistrationPreview(
            personName = state.personName,
            previewItems = state.previewItems,
            progress = state.progress,
            thumbnailBytesLoader = viewModel::readPreviewImageBytes,
            onRetake = viewModel::onRetake,
            onFinish = onFinish,
            onCancel = onBack
        )
    }
}
