package com.smritilens.re_lens.feature.reminders

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.RemindersRoute

fun NavGraphBuilder.remindersDestination(onBack: () -> Unit) {
    composable<RemindersRoute> {
        RemindersScreen(onBack = onBack)
    }
}
