package com.smritilens.re_lens

import androidx.compose.runtime.Composable
import androidx.navigation.compose.rememberNavController
import com.smritilens.re_lens.core.ui.theme.RElensTheme
import com.smritilens.re_lens.navigation.AppNavHost

@Composable
fun MemoryAssistantApp() {
    RElensTheme {
        val navController = rememberNavController()
        AppNavHost(navController = navController)
    }
}
