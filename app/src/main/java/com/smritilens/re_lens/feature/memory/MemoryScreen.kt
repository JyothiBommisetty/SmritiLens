package com.smritilens.re_lens.feature.memory

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.smritilens.re_lens.core.ui.components.AppScaffold

@Composable
fun MemoryScreen(onBack: () -> Unit) {
    AppScaffold(title = "Memory", onBack = onBack) {
        Text(text = "Memory Screen")
    }
}
