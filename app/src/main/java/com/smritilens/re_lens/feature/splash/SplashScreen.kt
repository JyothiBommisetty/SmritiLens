package com.smritilens.re_lens.feature.splash

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.ui.components.AppScaffold

@Composable
fun SplashScreen(
    viewModel: SplashViewModel = hiltViewModel(),
    onNavigateToHome: () -> Unit,
    onNavigateToOnboarding: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(uiState) {
        when (uiState) {
            SplashUiState.NavigateToHome -> onNavigateToHome()
            SplashUiState.NavigateToOnboarding -> onNavigateToOnboarding()
            SplashUiState.Ready -> Unit
        }
    }

    AppScaffold(title = "Splash") {
        Text(text = "Splash Screen")
    }
}
