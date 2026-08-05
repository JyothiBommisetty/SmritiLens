package com.smritilens.re_lens.feature.emergency

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.smritilens.re_lens.core.ui.components.AppScaffold

@Composable
fun EmergencyScreen(onBack: () -> Unit) {
    AppScaffold(title = "Emergency", onBack = onBack) {
        Text(text = "Emergency Screen")
    }
}
