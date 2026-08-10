package com.smritilens.re_lens.feature.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.EmptyState
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.components.ReminderCard
import com.smritilens.re_lens.core.ui.theme.Spacing

@Composable
fun RemindersScreen(onBack: () -> Unit) {
    val viewModel: RemindersViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()

    AppScaffold(title = "Reminders", onBack = onBack) {
        when (val state = uiState) {
            RemindersUiState.Loading -> LoadingIndicator(label = "Loading reminders…")

            RemindersUiState.Empty -> EmptyState(
                title = "No reminders yet",
                description = "Upcoming reminders will appear here."
            )

            is RemindersUiState.Error -> EmptyState(title = state.message)

            is RemindersUiState.Ready -> RemindersList(state.reminders)
        }
    }
}

@Composable
private fun RemindersList(reminders: List<RemindersUiState.ReminderItem>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.MD, vertical = Spacing.MD),
        verticalArrangement = Arrangement.spacedBy(Spacing.MD)
    ) {
        items(items = reminders, key = { it.reminderId }) { item ->
            ReminderCard(
                title = item.title,
                timeText = item.timeText,
                status = item.status
            )
        }
    }
}
