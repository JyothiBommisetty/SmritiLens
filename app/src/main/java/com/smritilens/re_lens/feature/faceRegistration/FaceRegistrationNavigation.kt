package com.smritilens.re_lens.feature.faceRegistration

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.FaceRegistrationWizardRoute

fun NavGraphBuilder.faceRegistrationDestination(
    onBack: () -> Unit,
    onFinish: () -> Unit,
    onCapture: (personId: String, step: FaceCaptureStep) -> Unit
) {
    composable<FaceRegistrationWizardRoute> {
        FaceRegistrationWizardScreen(
            onBack = onBack,
            onFinish = onFinish,
            onCapture = onCapture
        )
    }
}
