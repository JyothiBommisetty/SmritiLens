package com.smritilens.re_lens.feature.settings

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.smritilens.re_lens.core.ui.components.AppScaffold

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    AppScaffold(title = "Settings", onBack = onBack) {
        Text(text = "Settings Screen")
    }
}
