package com.smritilens.re_lens.feature.storage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.smritilens.re_lens.core.storage.StorageBytesFormatter
import com.smritilens.re_lens.core.storage.StorageCategoryUsage
import com.smritilens.re_lens.core.ui.components.AppScaffold
import com.smritilens.re_lens.core.ui.components.ConfirmationDialog
import com.smritilens.re_lens.core.ui.components.DangerButton
import com.smritilens.re_lens.core.ui.components.EmptyState
import com.smritilens.re_lens.core.ui.components.LoadingIndicator
import com.smritilens.re_lens.core.ui.components.SectionHeader
import com.smritilens.re_lens.core.ui.theme.CornerRadius
import com.smritilens.re_lens.core.ui.theme.Dimensions
import com.smritilens.re_lens.core.ui.theme.Spacing
import com.smritilens.re_lens.core.ui.theme.cardBody
import com.smritilens.re_lens.core.ui.theme.cardTitle

@Composable
fun StorageScreen(
    onBack: () -> Unit,
    viewModel: StorageViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var confirmPurge by remember { mutableStateOf(false) }

    AppScaffold(title = "Storage", onBack = onBack) {
        when (val state = uiState) {
            StorageUiState.Loading -> LoadingIndicator(label = "Measuring storage")

            is StorageUiState.Error -> EmptyState(title = state.message)

            is StorageUiState.Ready -> StorageContent(
                state = state,
                onRemove = { confirmPurge = true }
            )
        }
    }

    (uiState as? StorageUiState.Ready)?.let { state ->
        if (confirmPurge && state.orphanedCount > 0) {
            ConfirmationDialog(
                title = "Remove temporary files?",
                message = "This removes ${state.orphanedCount} capture file(s) no " +
                    "longer referenced by any person or the review queue " +
                    "(about ${StorageBytesFormatter.format(state.orphanedBytes)}). " +
                    "People, memories, reminders, conversations and models are kept.",
                confirmText = "Remove",
                onConfirm = {
                    confirmPurge = false
                    viewModel.purgeOrphans()
                },
                onDismiss = { confirmPurge = false }
            )
        }
    }
}

@Composable
private fun StorageContent(
    state: StorageUiState.Ready,
    onRemove: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.MD),
        verticalArrangement = Arrangement.spacedBy(Spacing.MD)
    ) {
        SectionHeader(
            title = "On-device storage",
            subtitle = "Everything is stored only on this device."
        )
        state.categories.forEach { category ->
            StorageCategoryRow(usage = category)
        }

        SectionHeader(
            title = "Temporary capture files",
            subtitle = "Photos no longer referenced by any person or the review queue."
        )
        if (state.orphanedCount == 0) {
            EmptyState(
                title = "Nothing to remove",
                description = "Every capture file is still referenced."
            )
        } else {
            Text(
                text = "${state.orphanedCount} file(s) · " +
                    StorageBytesFormatter.format(state.orphanedBytes),
                style = MaterialTheme.typography.cardBody(),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            DangerButton(
                text = if (state.isPurgeInProgress) {
                    "Removing…"
                } else {
                    "Remove temporary files"
                },
                onClick = onRemove,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isPurgeInProgress
            )
        }

        state.error?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.cardBody(),
                color = MaterialTheme.colorScheme.error
            )
        }
        state.purgeResult?.let { result ->
            Text(
                text = purgeResultMessage(result),
                style = MaterialTheme.typography.cardBody(),
                color = if (result.failedCount == 0) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.error
                }
            )
        }
    }
}

@Composable
private fun StorageCategoryRow(usage: StorageCategoryUsage) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CornerRadius.Large),
        colors = CardDefaults.cardColors(
            containerColor = colors.surfaceVariant,
            contentColor = colors.onSurface
        )
    ) {
        Column(modifier = Modifier.padding(Dimensions.CardContentPadding)) {
            Text(
                text = usage.category.displayName,
                style = MaterialTheme.typography.cardTitle(),
                color = colors.onSurface
            )
            Spacer(modifier = Modifier.height(Spacing.XS))
            Text(
                text = "${StorageBytesFormatter.format(usage.bytes)} · " +
                    "${usage.fileCount} file(s)",
                style = MaterialTheme.typography.cardBody(),
                color = colors.onSurfaceVariant
            )
        }
    }
}

private fun purgeResultMessage(result: StorageUiState.StoragePurgeResult): String {
    val freed = StorageBytesFormatter.format(result.removedBytes)
    return if (result.failedCount == 0) {
        "Removed ${result.removedCount} file(s) (${freed})."
    } else {
        "Removed ${result.removedCount} file(s) (${freed}). " +
            "${result.failedCount} file(s) could not be removed."
    }
}
