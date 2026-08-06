package com.smritilens.re_lens.feature.camera

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.CameraRoute

fun NavGraphBuilder.cameraDestination(onBack: () -> Unit) {
    composable<CameraRoute> {
        CameraPreviewScreen(onBack = onBack)
    }
}
