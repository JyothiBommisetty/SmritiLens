package com.smritilens.re_lens.feature.onboarding

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.smritilens.re_lens.core.ui.components.AppScaffold

@Composable
fun OnboardingScreen(onBack: () -> Unit) {
    AppScaffold(title = "Onboarding", onBack = onBack) {
        Text(text = "Onboarding Screen")
    }
}
