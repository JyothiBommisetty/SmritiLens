package com.smritilens.re_lens.feature.memory

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.MemoryRoute

fun NavGraphBuilder.memoryDestination(
    onBack: () -> Unit,
    onOpenMemory: (String) -> Unit
) {
    composable<MemoryRoute> {
        MemoryScreen(onBack = onBack, onOpenMemory = onOpenMemory)
    }
}
