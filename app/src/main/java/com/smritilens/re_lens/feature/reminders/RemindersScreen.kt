package com.smritilens.re_lens.feature.reminders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import com.smritilens.re_lens.core.model.ReminderStatus
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.ConfirmationDialog
import com.smritilens.re_lens.core.ui.components.EmptyState
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.components.ReminderCard
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody

@Composable
fun RemindersScreen(onBack: () -> Unit) {
    val viewModel: RemindersViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsState()
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }

    AppScaffold(title = "Reminders", onBack = onBack) {
        when (val state = uiState) {
            RemindersUiState.Loading -> LoadingIndicator(label = "Loading reminders…")

            RemindersUiState.Empty -> EmptyState(
                title = "No reminders yet",
                description = "Upcoming reminders will appear here."
            )

            is RemindersUiState.Error -> EmptyState(title = state.message)

            is RemindersUiState.Ready -> RemindersList(
                reminders = state.reminders,
                completingIds = state.completingIds,
                completionError = state.completionError,
                deletingIds = state.deletingIds,
                deletionError = state.deletionError,
                onComplete = viewModel::complete,
                onDelete = { pendingDeleteId = it }
            )
        }
    }

    pendingDeleteId?.let { reminderId ->
        ConfirmationDialog(
            title = "Delete this reminder?",
            message = "This reminder and its scheduled alert will be removed.",
            confirmText = "Delete",
            onConfirm = {
                pendingDeleteId = null
                viewModel.delete(reminderId)
            },
            onDismiss = { pendingDeleteId = null }
        )
    }
}

@Composable
private fun RemindersList(
    reminders: List<RemindersUiState.ReminderItem>,
    completingIds: Set<String>,
    completionError: String?,
    deletingIds: Set<String>,
    deletionError: String?,
    onComplete: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (completionError != null) {
            Text(
                text = completionError,
                style = MaterialTheme.typography.cardBody(),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = Spacing.MD, vertical = Spacing.SM)
            )
        }
        if (deletionError != null) {
            Text(
                text = deletionError,
                style = MaterialTheme.typography.cardBody(),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = Spacing.MD, vertical = Spacing.SM)
            )
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = Spacing.MD, vertical = Spacing.MD),
            verticalArrangement = Arrangement.spacedBy(Spacing.MD)
        ) {
            items(items = reminders, key = { it.reminderId }) { item ->
                ReminderCard(
                    title = item.title,
                    timeText = item.timeText,
                    status = item.status,
                    isCompleting = item.reminderId in completingIds,
                    onComplete = if (item.status == ReminderStatus.ACTIVE) {
                        { onComplete(item.reminderId) }
                    } else {
                        null
                    },
                    isDeleting = item.reminderId in deletingIds,
                    onDelete = { onDelete(item.reminderId) }
                )
            }
        }
    }
}
