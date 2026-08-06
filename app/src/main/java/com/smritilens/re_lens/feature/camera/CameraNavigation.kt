package com.smritilens.re_lens.feature.camera

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.smritilens.re_lens.navigation.CameraRoute

fun NavGraphBuilder.cameraDestination(
    onBack: () -> Unit,
    onCaptured: () -> Unit
) {
    composable<CameraRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<CameraRoute>()
        CameraPreviewScreen(
            onBack = onBack,
            personId = route.personId,
            captureAngleName = route.captureAngle,
            onCaptured = onCaptured
        )
    }
}
