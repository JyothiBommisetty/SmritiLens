package com.smritilens.re_lens.feature.reminders

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.smritilens.re_lens.core.ui.components.AppScaffold

@Composable
fun RemindersScreen(onBack: () -> Unit) {
    AppScaffold(title = "Reminders", onBack = onBack) {
        Text(text = "Reminders Screen")
    }
}
