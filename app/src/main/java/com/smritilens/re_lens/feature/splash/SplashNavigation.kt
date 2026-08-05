package com.smritilens.re_lens.feature.splash

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.SplashRoute

fun NavGraphBuilder.splashDestination(onNavigateToHome: () -> Unit) {
    composable<SplashRoute> {
        SplashScreen(onNavigateToHome = onNavigateToHome)
    }
}
