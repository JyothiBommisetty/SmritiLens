package com.smritilens.re_lens.feature.reminders

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.smritilens.re_lens.navigation.AddReminderRoute
import com.smritilens.re_lens.navigation.RemindersRoute

fun NavGraphBuilder.remindersDestination(
    onBack: () -> Unit,
    onAddReminder: () -> Unit
) {
    composable<RemindersRoute> {
        RemindersScreen(
            onBack = onBack,
            onAddReminder = onAddReminder
        )
    }
}

fun NavGraphBuilder.addReminderDestination(
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    composable<AddReminderRoute> {
        AddReminderScreen(
            onBack = onBack,
            onSaved = onSaved
        )
    }
}
