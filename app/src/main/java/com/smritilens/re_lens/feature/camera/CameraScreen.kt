package com.smritilens.re_lens.feature.camera

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.smritilens.re_lens.core.ui.components.AppScaffold

@Composable
fun CameraScreen(onBack: () -> Unit) {
    AppScaffold(title = "Camera", onBack = onBack) {
        Text(text = "Camera Screen")
    }
}
