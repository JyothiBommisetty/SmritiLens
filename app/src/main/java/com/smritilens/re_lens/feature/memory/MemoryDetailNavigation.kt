package com.smritilens.re_lens.feature.memory

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.MemoryDetailRoute

fun NavGraphBuilder.memoryDetailDestination(onBack: () -> Unit) {
    composable<MemoryDetailRoute> {
        MemoryDetailScreen(onBack = onBack)
    }
}
